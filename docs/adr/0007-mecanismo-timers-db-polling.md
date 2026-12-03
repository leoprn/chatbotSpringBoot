# ADR-0007: Mecanismo de disparo: polling a la base de datos cada 60 segundos

- **Estado**: Accepted
- **Fecha**: 2026-12-02
- **Decisores**: equipo de `chatbotSpringBoot`

## Contexto

ADR-0006 define la política de inactividad: recordatorio a los 12 minutos y cierre a los 15. Falta decidir cómo se dispara.

Se evaluaron:

- Polling a la base de datos.
- Redis con ZSET o Redisson `RDelayedQueue`.
- Redis TTL + keyspace notifications.
- SQS delay / EventBridge Scheduler.
- Postgres `FOR UPDATE SKIP LOCKED`.

La conclusión del análisis es que la regla se mide en minutos, la base ya es la fuente de verdad y el polling indexado tiene un costo despreciable a esta escala. Redis no compra performance ni precisión relevantes, y agrega infraestructura, dual-write y un nuevo modo de fallo.

## Decisión

1. **Polling a la base de datos cada 60 segundos**, configurable.

2. `@Scheduled(fixedDelayString = "${conversation.inactivity.check-interval:60s}")`. Se usa `fixedDelay` y no `fixedRate` para que una ejecución lenta no se solape con la siguiente.

3. Configuración tipada con `@ConfigurationProperties` y validación al arrancar:

```properties
conversation.inactivity.nudge-after=12m
conversation.inactivity.close-after=15m
conversation.inactivity.check-interval=60s
conversation.inactivity.batch-size=100
conversation.inactivity.nudge-message=¿Necesitas ayuda con algo más?
conversation.inactivity.farewell-message=Ha sido un placer ayudarte. ¡Hasta pronto!
```

Se valida que `nudge-after < close-after`, que las duraciones sean positivas y que `check-interval` tenga un mínimo razonable (por ejemplo, 10 segundos).

4. Índice `(status, last_user_message_at)` para las dos consultas de ADR-0006.

5. `LIMIT` + `ORDER BY last_user_message_at` para acotar el lote por ejecución.

6. Multi-instancia: reclamar candidatas con `FOR UPDATE SKIP LOCKED` o `UPDATE ... RETURNING`, para que dos instancias no procesen la misma conversación.

```sql
SELECT id
FROM conversations
WHERE status = 'ACTIVE'
  AND last_user_message_at IS NOT NULL
  AND last_user_message_at <= :threshold
ORDER BY last_user_message_at
LIMIT :batchSize
FOR UPDATE SKIP LOCKED;
```

La transacción de reclamo debe ser corta. No se sostiene un lock durante un LLM o un push.

7. Idempotencia con OCC (ADR-0004) + `nudge_sent_at`/`status`. Un conflicto de versión se ignora y se reintenta en el siguiente tick.

8. `Clock` inyectado para tests deterministas.

9. Métricas y logs: candidatas encontradas, procesadas, conflictos y duración. Si el poll empieza a doler, se ve en las métricas antes de que sea un incidente.

10. **No se agrega Redis en esta versión.**

## Consecuencias

Positivas:

- Cero infraestructura nueva y cero costo operativo adicional.
- La fuente de verdad y el scheduler son el mismo sistema: sobrevive reinicios sin reconciliación.
- 0.017 QPS por instancia a 60 segundos: despreciable frente al tráfico normal.
- La latencia de hasta 60 segundos es irrelevante para una regla de 12/15 minutos.
- El trigger queda detrás de un puerto; migrar a Redis más adelante no toca el dominio.

Negativas:

- La base recibe una consulta periódica (barata con índice, pero no cero).
- Si la base es serverless con scale-to-zero, el poll la mantiene despierta.
- No es la opción para precisión sub-minuto ni para millones de conversaciones con la base saturada.
- `SKIP LOCKED` requiere una transacción de reclamo corta.

## Cuándo revisar esta decisión

- El poll aparece entre las queries más costosas o compite con tráfico de usuario.
- Hay millones de conversaciones activas y los lotes vencidos son grandes.
- Se necesita precisión sub-minuto.
- La base es serverless y el poll impide scale-to-zero.
- Ya existe Redis en producción por otras razones.

En esos casos, la evolución es Redis ZSET / Redisson `RDelayedQueue`, manteniendo la base como fuente de verdad y un sweep de reconciliación. Nunca keyspace notifications como única fuente.

## Alternativas consideradas

- **Redis ZSET / Redisson**: buena opción a escala; añade infraestructura, dual-write y reconciliación. Se pospone.
- **Redis TTL + keyspace notifications**: descartado como fuente única; pierde eventos si la app está caída y no tiene replay.
- **SQS delay / EventBridge**: buena opción cloud; lock-in y límite de 15 minutos en SQS.
- **Quartz con JobStore JDBC**: robusto, pero más pesado y sigue usando la base.
- **Timers en memoria**: descartado; se pierden al reiniciar y no funcionan con varias instancias.
