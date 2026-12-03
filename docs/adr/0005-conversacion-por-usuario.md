# ADR-0005: Conversación por usuario y ciclo de vida ACTIVE/CLOSED

- **Estado**: Accepted
- **Fecha**: 2026-12-02
- **Decisores**: equipo de `chatbotSpringBoot`

## Contexto

Hoy `Conversation` no tiene dueño: cualquier cliente puede listar y leer todas las conversaciones. Además, el estado solo contempla `ACTIVE` y `ARCHIVED`, y no hay una regla que impida que un mismo usuario tenga varias conversaciones abiertas a la vez.

El requisito de negocio es:

- Cada conversación pertenece a un usuario.
- Una conversación no debe tener más de un usuario interactuando con el bot.
- La conversación está `ACTIVE` o `CLOSED`.
- El cierre ocurre por inactividad (ver ADR-0006).

## Decisión

1. Añadir el value object `UserId` y una referencia por identidad en `Conversation`:

```java
public record UserId(UUID value) {
    public UserId {
        Objects.requireNonNull(value, "userId es obligatorio");
    }
}
```

2. `Conversation` guarda `userId` y lo recibe en `start(...)`. Se referencia por ID, no se modela un agregado `User` en este bounded context.

3. Renombrar el estado `ARCHIVED` a `CLOSED`. `ConversationStatus` queda con `ACTIVE` y `CLOSED`. El método `archive()` se reemplaza por `close(Instant now, String farewellText)`.

4. Garantizar **una sola conversación `ACTIVE` por usuario**. Para que funcione tanto en Postgres como en H2 (los tests usan H2), se usa una columna nullable `active_user_id` con restricción única:

   - `active_user_id = user_id` mientras la conversación está `ACTIVE`.
   - `active_user_id = null` cuando está `CLOSED`.
   - Una restricción `UNIQUE (active_user_id)` permite muchos `NULL` pero un solo `ACTIVE` por usuario.

   En producción, la alternativa equivalente es un índice parcial de Postgres:

   ```sql
   CREATE UNIQUE INDEX uq_active_conversation_per_user
   ON conversations (user_id)
   WHERE status = 'ACTIVE';
   ```

5. `POST /conversations` es idempotente por usuario: si ya existe una conversación `ACTIVE`, devuelve esa en lugar de crear otra.

6. Todos los endpoints validan propiedad. Si el `userId` del recurso no coincide con el solicitante, se responde `404` (no `403`, para no revelar la existencia de conversaciones ajenas).

7. El `userId` del solicitante debe venir del contexto de autenticación. Mientras el proyecto no tenga seguridad, se acepta en el header `X-User-Id` (UUID) en todos los endpoints, con una nota explícita de que en producción no se confía en un valor enviado por el cliente. El header es preferible al body porque también aplica a `GET` y a listados, y porque no contamina los comandos de creación de recursos.

8. Migración de datos existentes: `UPDATE conversations SET status = 'CLOSED' WHERE status = 'ARCHIVED';`. Si no hay datos que conservar, se puede truncar la tabla en el entorno de demo. El script idempotente para la demo está en [`docs/migrations/001-conversations-por-usuario.sql`](../migrations/001-conversations-por-usuario.sql).

## Consecuencias

Positivas:

- Aislamiento de datos por usuario y eliminación de un IDOR evidente.
- Se evita que un usuario tenga dos conversaciones activas compitiendo.
- El cierre deja un estado terminal claro: `CLOSED` no admite mensajes nuevos.

Negativas:

- Hay que poblar `userId` en todos los flujos y tests.
- La restricción única puede producir conflictos que la aplicación debe traducir (por ejemplo, dos `POST` simultáneos del mismo usuario).
- La migración de `ARCHIVED` a `CLOSED` requiere cuidado si hay datos reales.

## Alternativas consideradas

- **No añadir `userId`**: descartado; impide el aislamiento y el requisito de negocio.
- **Permitir varias conversaciones activas por usuario**: descartado para esta versión; complica la UX y el cierre por inactividad.
- **Borrado lógico en vez de estado `CLOSED`**: descartado; el estado es parte del lenguaje del dominio y el historial debe conservarse.
- **`userId` desde el body en producción**: descartado; se toma del token/principal.
