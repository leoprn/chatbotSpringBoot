# Architecture Decision Records (ADR)

Registro de las decisiones de arquitectura de `chatbotSpringBoot`.

Un ADR guarda **el porqué** de una decisión, no el cómo. Se escribe una vez y no se reescribe: si la decisión cambia, se crea un ADR nuevo que reemplaza al anterior.

## Estados

- **Proposed**: propuesta, todavía no decidida.
- **Accepted**: decisión tomada (implementada o pendiente de implementar).
- **Deprecated**: ya no se recomienda, pero no hay reemplazo.
- **Superseded by ADR-XXXX**: reemplazada por otra decisión.

## Índice

| ADR | Título | Estado |
|---|---|---|
| [0001](0001-arquitectura-hexagonal-ddd.md) | Arquitectura hexagonal con DDD táctico por bounded context | Accepted |
| [0002](0002-puertos-devuelven-output-models.md) | Los puertos de entrada devuelven output models, no agregados | Proposed |
| [0003](0003-politica-de-fallo-llamada-llm.md) | Política de fallo para la llamada al LLM | Proposed |
| [0004](0004-concurrencia-optimista.md) | Control de concurrencia optimista en `Conversation` | Accepted |
| [0005](0005-conversacion-por-usuario.md) | Conversación por usuario y ciclo de vida ACTIVE/CLOSED | Accepted |
| [0006](0006-recordatorio-y-cierre-por-inactividad.md) | Recordatorio y cierre automático por inactividad | Accepted |
| [0007](0007-mecanismo-timers-db-polling.md) | Mecanismo de disparo: polling a la base de datos cada 60 s | Accepted |
| [0008](0008-inyeccion-mensajes-invocacion-directa.md) | Inyección de mensajes canónicos: invocación directa, no eventos de dominio | Accepted |
| [0009](0009-reclamo-candidatas-occ.md) | Reclamo de candidatas: OCC suficiente, `SKIP LOCKED` diferido | Accepted |

## Plantilla

```markdown
# ADR-XXXX: Título

- **Estado**: Proposed | Accepted | Deprecated | Superseded by ADR-YYYY
- **Fecha**: YYYY-MM-DD
- **Decisores**: ...

## Contexto

Qué problema hay y qué restricciones existen.

## Decisión

Qué se decide hacer.

## Consecuencias

Qué mejora, qué empeora y qué deuda se acepta.

## Alternativas consideradas

Qué otras opciones había y por qué no se eligieron.
```
