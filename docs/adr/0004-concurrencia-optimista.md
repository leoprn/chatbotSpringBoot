# ADR-0004: Control de concurrencia optimista en `Conversation`

- **Estado**: Accepted
- **Fecha**: 2026-12-02
- **Decisores**: equipo de `chatbotSpringBoot`

## Contexto

`Conversation` se lee en una transacción, se modifica en memoria y se guarda en otra. No hay campo de versión ni bloqueo.

Escenario de *lost update*:

```
Petición A: lee conversación (versión 3)
Petición B: lee conversación (versión 3)
Petición A: añade mensaje y guarda (versión 4)
Petición B: añade mensaje y guarda (versión 4)  ← pisa metadatos y decide sobre historial viejo
```

El repositorio re-lee la entidad dentro de `save`, así que los mensajes nuevos no se duplican, pero `updatedAt`, `status` y la decisión de negocio (por ejemplo, la comprobación de conversación archivada) se tomaron sobre una lectura obsoleta.

## Decisión

Aplicar **Optimistic Concurrency Control (OCC)** con un campo de versión.

1. `Conversation` incorpora `long version`; `start()` lo inicializa a `0` y `reconstitute(...)` lo recibe.
2. `ConversationJpaEntity` añade `@Version`, que JPA incrementa en cada `UPDATE`.
3. `ConversationPersistenceMapper` propaga la versión en ambos sentidos.
4. `PostgresConversationRepositoryAdapter.save` compara la versión con la que se cargó el agregado:

```java
if (existing.getVersion() != conversation.getVersion()) {
    throw new OptimisticLockingFailureException(
            "La conversación fue modificada por otra petición"
    );
}
```

Importante: la comprobación debe usar la versión que traía el agregado, **no** la de la entidad recién releída. Si se compara con la recién leída, la comprobación siempre pasa y el OCC no sirve.

5. `ConversationExceptionHandler` mapea `OptimisticLockingFailureException` a `409 Conflict`.

## Consecuencias

Positivas:

- Detecta escrituras concurrentes sin bloquear filas.
- No penaliza las lecturas, que son la operación más frecuente.
- El conflicto se vuelve explícito en lugar de silencioso.

Negativas:

- El cliente debe manejar `409`.
- Hay que propagar la versión por el mapper y por las firmas del dominio.
- Reintentar automáticamente solo es seguro si la operación es idempotente (ver ADR-0003); si no, un reintento puede repetir la llamada al LLM.

## Alternativas consideradas

- **Bloqueo pesimista (`SELECT ... FOR UPDATE`)**: bloquea la fila durante la operación. Inaceptable si la llamada al LLM ocurre dentro de ese intervalo.
- **Aislamiento `SERIALIZABLE`**: más caro y propenso a abortos; innecesario para este caso.
- **No hacer nada**: se aceptan lost updates. Descartado porque el estado se corrompe en silencio.
