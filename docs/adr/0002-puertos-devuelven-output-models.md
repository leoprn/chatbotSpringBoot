# ADR-0002: Los puertos de entrada devuelven output models, no agregados

- **Estado**: Proposed
- **Fecha**: 2026-12-02
- **Decisores**: equipo de `chatbotSpringBoot`

## Contexto

Hoy los puertos de entrada exponen el modelo de dominio:

- `CreateConversationUseCase.execute(...)` devuelve `Conversation`.
- `GetConversationUseCase.execute(...)` devuelve `Conversation`.
- `ListConversationsUseCase.execute()` devuelve `List<Conversation>`.
- `SendMessageResult` contiene dos `Message` del dominio.

El adaptador web importa `Conversation` y `Message` y los convierte a `ConversationResponse` / `SendMessageResponse`.

El JSON HTTP está limpio, pero la frontera de aplicación no: cualquier adaptador que use el puerto recibe el agregado completo y puede leer todos sus getters. El puerto deja de describir **qué necesita el caso de uso** y pasa a describir **cómo está construido el dominio**.

Consecuencias prácticas:

- Cualquier cambio en los getters del agregado rompe a todos los adaptadores.
- Los tests de los adaptadores necesitan construir agregados.
- Si un getter toca una relación lazy fuera de la transacción, aparece `LazyInitializationException`.
- No se puede evolucionar el dominio sin revisar el contrato de aplicación.

Vernon (IDDD, cap. 14, sección "User Interface") enumera alternativas para llevar estado a la presentación: DTOs, mediator, domain payload objects y state. La idea común es no filtrar el modelo de dominio hacia afuera.

## Decisión

Introducir **output models** de aplicación y devolverlos desde los puertos de entrada.

```java
// application/port/in/ConversationView.java
public record ConversationView(
        ConversationId id,
        String title,
        ConversationStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}

// application/port/in/MessageView.java
public record MessageView(
        MessageId id,
        MessageRole role,
        String content,
        Instant createdAt
) {
}

// application/port/in/SendMessageResult.java
public record SendMessageResult(
        ConversationId conversationId,
        MessageView userMessage,
        MessageView assistantMessage
) {
}
```

Reglas:

- Los casos de uso devuelven `ConversationView` / `MessageView`, nunca el agregado.
- El mapeo dominio → view se hace al final del servicio de aplicación, o en un `ConversationViewMapper` dentro de `application`.
- El adaptador web mapea view → `*Response`. Las anotaciones de validación y OpenAPI se quedan en el adaptador.
- El dominio no cambia.

## Consecuencias

Positivas:

- El contrato de aplicación es estable e independiente del agregado.
- El adaptador web deja de depender de `domain`.
- Se evita exponer relaciones lazy y se controla qué datos salen.

Negativas:

- Aparece código de mapeo adicional.
- Duplicación aparente entre `ConversationView` y `ConversationResponse`.
- Si se hacen muchos casos de uso triviales, la ceremonia pesa.

## Alternativas consideradas

- **Dejar la fuga y documentarla**: válido para una demo, pero conviene registrarlo como deuda consciente.
- **Mediator / assembler**: un componente de aplicación arma la vista a partir del agregado. Es compatible con esta decisión y puede ser el lugar del mapeo.
- **Domain payload objects**: objetos de dominio diseñados para compartirse. Añade conceptos al dominio; descartado por ahora.
- **Devolver `Map` o el agregado serializado**: descartado por acoplamiento y pérdida de tipado.
