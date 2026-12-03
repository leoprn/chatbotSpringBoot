# ADR-0003: Política de fallo para la llamada al LLM

- **Estado**: Proposed
- **Fecha**: 2026-12-02
- **Decisores**: equipo de `chatbotSpringBoot`

## Contexto

`SendMessageService` ejecuta:

```
1. findById(conversationId)
2. conversation.addUserMessage(content)        // en memoria
3. llmChatPort.generateReply(historial)        // I/O remoto, puede tardar y fallar
4. conversation.addAssistantMessage(reply)     // en memoria
5. conversationRepository.save(conversation)   // transacción
```

La llamada al LLM está fuera de la transacción de `save`, lo cual es correcto: no se mantiene una transacción de base de datos abierta durante una llamada remota. Pero no hay política de fallo:

- Si falla el paso 3, el mensaje del usuario nunca se guardó y se pierde.
- Si falla el paso 5, se gastaron tokens y no se persistió nada.
- Si el cliente reintenta el POST, se duplica el mensaje y se vuelve a llamar al LLM.

No existe una transacción ACID que abarque Postgres y el proveedor del LLM. Hay que elegir qué se pierde y qué se recupera.

## Decisión

Adoptar un flujo incremental en cuatro pasos.

1. **Persistir el mensaje del usuario antes de llamar al LLM.** Modelar el turno con estado `PENDING → COMPLETED | FAILED`. El mensaje del usuario deja de perderse.
2. **Timeout explícito y reintentos acotados** solo para errores transitorios (timeout, HTTP 429, 5xx). No reintentar errores 4xx de validación. Añadir circuit breaker si el proveedor se cae de forma sostenida.
3. **Idempotencia**: aceptar una `Idempotency-Key` del cliente o un `clientMessageId` con restricción única. Un reintento devuelve el resultado ya almacenado en lugar de volver a llamar al LLM.
4. **Semántica HTTP explícita**: `502`/`503` si el LLM falla y el turno queda reintentable; `409` si hay conflicto de concurrencia (ver ADR-0004).

Implementación sugerida sin partir el endpoint en dos llamadas HTTP: usar `TransactionTemplate` para abrir dos transacciones dentro del mismo método.

```java
// 1) transacción corta: guardar el mensaje del usuario
MessageView userMessage = tx.execute(status -> {
    Conversation c = repository.findById(id).orElseThrow(...);
    Message m = c.addUserMessage(content);
    repository.save(c);
    return MessageView.from(m);
});

// 2) I/O remoto fuera de transacción, con timeout/retry
String reply = llmChatPort.generateReply(history);

// 3) transacción corta: guardar la respuesta
return tx.execute(status -> {
    Conversation c = repository.findById(id).orElseThrow(...);
    Message m = c.addAssistantMessage(reply);
    repository.save(c);
    return new SendMessageResult(id, userMessage, MessageView.from(m));
});
```

Si el proveedor falla, el turno queda `FAILED`/reintentable y el mensaje del usuario ya está persistido.

## Consecuencias

Positivas:

- El mensaje del usuario no se pierde.
- Los reintentos son seguros y no duplican coste.
- El cliente puede mostrar un estado "escribiendo…" y reintentar.

Negativas:

- La operación deja de ser atómica: puede existir un turno `PENDING` sin respuesta.
- Hay que decidir qué hacer con turnos `PENDING` huérfanos (job de limpieza o timeout).
- Más estados, más tests y más código.

## Alternativas consideradas

- **Dejar el flujo actual**: aceptable para una demo, pero pierde mensajes y duplica coste en reintentos.
- **Outbox + worker asíncrono**: es la versión de producción. Persiste el mensaje y un evento en la misma transacción; un worker llama al LLM y guarda la respuesta. Requiere cola y polling/SSE en el cliente. Se pospone hasta que el producto lo pida.
- **Saga / process manager**: pensado para procesos largos con varios pasos y compensaciones. Sobredimensionado para un único turno.
- **Meter la llamada al LLM dentro de la transacción**: peor opción. Transacción larga, remota y con locks.
