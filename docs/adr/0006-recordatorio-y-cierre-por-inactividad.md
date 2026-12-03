# ADR-0006: Recordatorio y cierre automático por inactividad

- **Estado**: Accepted
- **Fecha**: 2026-12-02
- **Decisores**: equipo de `chatbotSpringBoot`

> El mecanismo de disparo se decide en [ADR-0007](0007-mecanismo-timers-db-polling.md); la forma de inyectar los mensajes, en [ADR-0008](0008-inyeccion-mensajes-invocacion-directa.md).

## Contexto

Regla de negocio:

- A los **12 minutos** sin mensajes del usuario, el bot envía un recordatorio: "¿Necesitas ayuda con algo más?".
- A los **15 minutos** sin respuesta, el bot se despide y la conversación pasa a `CLOSED`.
- Si el usuario responde, el reloj se reinicia.

El error clásico es medir la inactividad con `updatedAt`. El recordatorio de los 12 minutos actualiza `updatedAt`, así que el cierre se dispararía a los 27 minutos (12 + 15) y no a los 15. Hay que separar el reloj del usuario del reloj de auditoría.

## Decisión

### Campos del agregado

- `lastUserMessageAt`: instante del último mensaje **del usuario**. Es el único reloj que cuenta para la inactividad. Es `null` hasta el primer mensaje del usuario.
- `nudgeSentAt`: instante del recordatorio enviado en el ciclo actual. Se reinicia a `null` cuando el usuario vuelve a escribir.
- `closedAt`: instante del cierre.
- `updatedAt` sigue existiendo, pero solo para auditoría. **No se usa para decidir inactividad.**

### Máquina de estados

```
ACTIVE --(12 min sin mensaje del usuario, sin nudge)--> ACTIVE + mensaje NUDGE
ACTIVE --(15 min sin mensaje del usuario)-------------> CLOSED + mensaje FAREWELL
ACTIVE --(mensaje del usuario)------------------------> ACTIVE, reloj reiniciado
CLOSED --(cualquier mensaje)--------------------------> error de dominio (409)
```

Reglas:

- El recordatorio no actualiza `lastUserMessageAt`.
- El recordatorio se envía una vez por ciclo de inactividad. Un mensaje del usuario inicia un ciclo nuevo.
- Si el job estuvo caído y una conversación ya superó los 15 minutos, se omite el recordatorio y se cierra directamente. No tiene sentido preguntar "¿algo más?" para despedirse inmediatamente.
- Una conversación sin ningún mensaje del usuario (`lastUserMessageAt == null`) no se nudged ni se cierra. Si se quiere limpiar conversaciones vacías, eso es otro job.

### Mensajes automáticos

Los textos son **canónicos, no generados por el LLM**:

- Deterministas y baratos.
- No añaden latencia ni una ventana de fallo remoto al job.
- Se configuran por propiedades:

```properties
conversation.inactivity.nudge-after=12m
conversation.inactivity.close-after=15m
conversation.inactivity.nudge-message=¿Necesitas ayuda con algo más?
conversation.inactivity.farewell-message=Ha sido un placer ayudarte. ¡Hasta pronto!
conversation.inactivity.check-interval=60s
```

Se valida al arrancar que `nudge-after < close-after`.

### Disparador: job de polling, no timers en memoria

Se implementa un **adaptador de entrada programado** que llama a un caso de uso de aplicación:

```
infrastructure/adapter/in/scheduler/ConversationInactivityScheduler  (@Scheduled)
        ↓
application/port/in/ProcessInactivityUseCase
        ↓
application/service/ProcessInactivityService
        ↓
domain/port/out/ConversationRepository  (candidatas)
        ↓
Conversation.nudge(...) / Conversation.close(...)
```

El scheduler es un adaptador de entrada igual que el controlador web. El dominio no sabe que existe un reloj.

Se usa `@Scheduled(fixedDelayString = "${conversation.inactivity.check-interval:60s}")`: espera a que termine la ejecución anterior antes de volver a empezar y evita solapamientos dentro de una instancia. El intervalo es configurable (60 segundos por defecto). El detalle del mecanismo y su análisis están en [ADR-0007](0007-mecanismo-timers-db-polling.md).

### Consultas

Dos consultas separadas, con índice `(status, last_user_message_at)`:

```sql
-- candidatas a recordatorio: entre 12 y 15 minutos, sin nudge en este ciclo
SELECT * FROM conversations
WHERE status = 'ACTIVE'
  AND last_user_message_at IS NOT NULL
  AND last_user_message_at <= :nudgeThreshold
  AND last_user_message_at >  :closeThreshold
  AND nudge_sent_at IS NULL
ORDER BY last_user_message_at
LIMIT :batchSize;

-- candidatas a cierre: 15 minutos o más
SELECT * FROM conversations
WHERE status = 'ACTIVE'
  AND last_user_message_at IS NOT NULL
  AND last_user_message_at <= :closeThreshold
ORDER BY last_user_message_at
LIMIT :batchSize;
```

`batchSize` acota el trabajo por ejecución (por ejemplo, 100).

### Idempotencia y concurrencia

- El job puede ejecutarse varias veces o en varias instancias. `nudgeSentAt` y `status` evitan duplicados.
- Se aplica OCC (ADR-0004). Si el usuario escribe entre la lectura y el guardado del job, el `save` del job falla con `OptimisticLockingFailureException`. El job ignora ese conflicto y lo reintenta en el siguiente tick, cuando `lastUserMessageAt` ya es reciente.
- El recordatorio y la despedida se persisten en la misma transacción que el cambio de estado. Si el guardado falla, no queda un mensaje huérfano.

### Entrega al usuario

En este proyecto "enviar" significa **persistir un mensaje del asistente**. El cliente lo ve al consultar la conversación. No hay push en el alcance actual. Si más adelante se añade WebSocket/SSE, la entrega debe salir por un outbox para no perder mensajes entre el commit y el envío.

### Tipo de mensaje

Se recomienda añadir `MessageKind` para distinguir `CHAT`, `NUDGE`, `FAREWELL` y `SYSTEM`. El `MessageRole` sigue indicando quién habla (USER/ASSISTANT). Así el cliente puede renderizar el recordatorio de forma distinta y el LLM puede filtrar estos mensajes si hace falta.

## Consecuencias

Positivas:

- El estado sobrevive a reinicios: no hay timers en memoria que se pierdan.
- Funciona con varias instancias sin coordinación extra, gracias a OCC.
- Es testeable: el reloj se inyecta y los tests fijan `Instant`.
- El cierre es determinista y auditable.

Negativas:

- La ejecución es periódica: el recordatorio y el cierre pueden llegar hasta `check-interval` tarde (60 segundos por defecto). Es aceptable para esta regla.
- Hay que mantener dos consultas y sus índices.
- Sin OCC, dos instancias podrían duplicar el recordatorio. OCC no es opcional aquí.
- Aparecen estados intermedios (`nudgeSentAt`, `closedAt`) que hay que modelar y testear.

## Alternativas consideradas

- **Un timer en memoria por conversación (`TaskScheduler`)**: se pierde al reiniciar y no funciona con varias instancias. Descartado.
- **Quartz / cola de mensajes diferidos**: más preciso y robusto, pero añade infraestructura que este proyecto no necesita todavía.
- **Outbox + worker asíncrono**: la opción de producción si hay push o alto volumen. Se pospone.
- **Generar el recordatorio y la despedida con el LLM**: más personalización, pero añade coste, latencia y fallos remotos a un job que debe ser barato y fiable. Descartado.
- **Medir la inactividad con `updatedAt`**: bug asegurado; el recordatorio reinicia el contador. Descartado.

## Preguntas abiertas de producto

1. Si el usuario responde "no, gracias" al recordatorio, ¿se cierra de inmediato o se esperan los 15 minutos? La implementación propuesta espera los 15 minutos.
2. ¿El recordatorio se repite en cada ciclo de inactividad o solo una vez por conversación? La implementación propuesta lo repite por ciclo (se reinicia con cada mensaje del usuario). Si molesta, se cambia a una vez por conversación sin tocar el scheduler.
3. ¿Las conversaciones sin ningún mensaje del usuario deben cerrarse? La implementación propuesta las ignora.
