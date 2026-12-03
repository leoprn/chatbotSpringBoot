# ADR-0008: Inyección de mensajes canónicos: invocación directa, no eventos de dominio

- **Estado**: Accepted
- **Fecha**: 2026-12-02
- **Decisores**: equipo de `chatbotSpringBoot`

## Contexto

El job de inactividad detecta que una conversación necesita un recordatorio o un cierre. Hay que decidir cómo se inyecta el mensaje canónico:

- ¿El job publica un evento de dominio y un handler inserta el mensaje?
- ¿O el caso de uso invoca directamente al agregado?

También hay que decidir si el cierre o el recordatorio deben emitir eventos de dominio.

## Decisión

1. **El scheduler es un adaptador de entrada** y llama directamente a `ProcessInactivityUseCase`. No publica un evento para llegar al caso de uso.

2. **El caso de uso invoca al agregado**: `conversation.nudge(now, text)` o `conversation.close(now, farewell)`. El mensaje canónico y el cambio de estado se persisten en la misma transacción.

3. **La política de tiempo es un objeto puro de dominio** (`InactivityPolicy`) o un método que recibe el estado de la conversación y `now`, y devuelve `NONE`, `NUDGE` o `CLOSE`. No tiene I/O ni conoce el scheduler.

4. **No se usan eventos de dominio para orquestar el caso de uso ni para insertar el mensaje.** El evento no reemplaza una llamada directa dentro de la misma transacción.

5. **Sí se pueden emitir eventos de dominio como hechos pasados** (`ConversationNudged`, `ConversationClosed`) para reacciones posteriores al commit: push/WebSocket, analítica, CRM, read models. Si la entrega debe garantizarse, se publican por outbox.

6. Los eventos se nombran en pasado. `SendNudge` o `CloseConversation` son comandos, no eventos.

Flujo:

```
Scheduler (adaptador de entrada)
  → ProcessInactivityUseCase
      → InactivityPolicy.decide(conversation, now)
      → Conversation.nudge(...) / close(...)
      → ConversationRepository.save(conversation)
          → (opcional) registra ConversationNudged / ConversationClosed
  → after commit: handlers de reacción (push, analítica, CRM)
```

## Por qué

- **Atomicidad**: el mensaje y el estado cambian juntos. Con un evento, el mensaje podría insertarse después del cierre o perderse si el handler falla.
- **Orden**: no hay riesgo de recibir `ConversationClosed` antes que `ConversationNudged`.
- **Simplicidad**: no se agrega un handler, un bus ni una capa de indirección para un flujo secuencial.
- **Idempotencia**: OCC + `nudgeSentAt`/`status` resuelven los reintentos sin coordinar consumidores.
- **Testabilidad**: el caso de uso es una unidad; la política es una función pura.
- **DDD**: un evento de dominio es un hecho del negocio, no una instrucción de control de flujo. Usarlo como comando es un anti-patrón.

## Consecuencias

Positivas:

- Flujo simple, atómico y fácil de testear.
- No se introduce un bus de eventos ni consistencia eventual innecesaria.
- Los eventos quedan disponibles para integraciones futuras, sin acoplar el núcleo.

Negativas:

- Si mañana otro bounded context necesita reaccionar al cierre, hay que añadir el evento y su publicación. Es un cambio aditivo.
- El scheduler y el caso de uso están acoplados por el puerto de entrada, que es exactamente lo deseado.

## Alternativas consideradas

- **Evento `InactivityDetected` → handler → caso de uso**: descartado; indirección sin beneficio, con pérdida/duplicación de eventos.
- **El agregado emite `ConversationClosed` y un handler inserta la despedida**: descartado; rompe atomicidad y orden. La despedida es parte del cierre, no una reacción.
- **Spring `ApplicationEventPublisher` para todo**: descartado como mecanismo por defecto. Se usa solo para reacciones, con `@TransactionalEventListener(AFTER_COMMIT)`.
- **Saga / process manager**: descartado; el flujo es de un solo agregado y una sola transacción.
