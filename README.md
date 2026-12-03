# chatbotSpringBoot

API de chatbot construida con Spring Boot, arquitectura hexagonal y DDD táctico. Gestiona
conversaciones persistentes por usuario contra un LLM servido localmente (LM Studio) a través
de Spring AI, e incluye recordatorio y cierre automático por inactividad.

- **Java 25** · **Spring Boot 4.2.0** · **Gradle 9.9.3**
- Un único bounded context: `conversation`
- PostgreSQL en producción/local, H2 en tests
- Documentación de API con OpenAPI/Swagger

---

## Tabla de contenidos

- [Características](#características)
- [Stack](#stack)
- [Arquitectura](#arquitectura)
- [Modelo de dominio](#modelo-de-dominio)
- [API REST](#api-rest)
- [Configuración](#configuración)
- [Cómo ejecutar](#cómo-ejecutar)
- [Tests](#tests)
- [Base de datos](#base-de-datos)
- [Decisiones de arquitectura](#decisiones-de-arquitectura)
- [Limitaciones conocidas y roadmap](#limitaciones-conocidas-y-roadmap)

---

## Características

- Conversaciones por usuario con ciclo de vida `ACTIVE` / `CLOSED`.
- Una sola conversación activa por usuario.
- Historial completo de mensajes persistido y ordenado.
- Respuestas generadas por un LLM compatible con la API de OpenAI (LM Studio).
- Control de concurrencia optimista (OCC) sobre las conversaciones.
- Job de inactividad: recordatorio a los 12 minutos y cierre a los 15 minutos.
- Manejo de errores con `ProblemDetail` (RFC 9457).
- Validación de requests y documentación OpenAPI.

## Stack

| Componente | Versión / herramienta |
|---|---|
| Lenguaje | Java 25 |
| Framework | Spring Boot 4.2.0 |
| Build | Gradle 9.9.3 (wrapper incluido) |
| Persistencia | Spring Data JPA + Hibernate, PostgreSQL |
| LLM | Spring AI 2.1.0 (`spring-ai-starter-model-openai`) |
| Documentación | springdoc-openapi 3.2.1 |
| Tests | JUnit 5, AssertJ, H2 |
| Utilidades | Lombok, Spring Boot DevTools |

## Arquitectura

Arquitectura **hexagonal** con **DDD táctico**, organizada por bounded context y, dentro de
él, por capas. La dirección de dependencias es:

```
infrastructure → application → domain
```

El dominio no importa Spring, Jakarta ni Swagger.

```
src/main/java/com/example/chatbotSpringBoot/
└── conversation/
    ├── domain/                       # Núcleo: sin framework
    │   ├── model/                    # Conversation, Message, value objects, enums
    │   ├── policy/                   # InactivityPolicy (lógica pura)
    │   ├── exception/                # Excepciones de negocio
    │   └── port/out/                 # ConversationRepository, LlmChatPort
    ├── application/
    │   ├── port/in/                  # Casos de uso + Command/Result
    │   └── service/                  # Implementación de los casos de uso
    └── infrastructure/
        ├── adapter/in/web/           # Controller, DTOs HTTP, exception handler
        ├── adapter/in/scheduler/     # Job @Scheduled de inactividad
        ├── adapter/out/persistence/  # JPA: entidades, mapper, repositorio
        ├── adapter/out/ai/           # Spring AI: adaptador del LLM
        └── config/                   # Cableado de beans y properties
```

Puntos clave:

- Los puertos de salida viven en `domain/port/out` porque expresan necesidades del dominio.
- Los casos de uso se cablean como beans en `infrastructure/config`, no con `@Service`.
- Los DTOs HTTP (`*Request`, `*Response`) viven en el adaptador web.
- Los textos de recordatorio/despedida son canónicos, no los genera el LLM.

Ver [ADR-0001](docs/adr/0001-arquitectura-hexagonal-ddd.md) para el detalle y las alternativas.

### Flujo de un mensaje

```
POST /api/v1/conversations/{id}/messages
        │
        ▼
ConversationController (adaptador de entrada)
        │
        ▼
SendMessageUseCase → SendMessageService
        │
        ├─ ConversationRepository.findById(...)      # verifica pertenencia al usuario
        ├─ Conversation.addUserMessage(...)
        ├─ LlmChatPort.generateReply(historial)      # Spring AI → LM Studio
        ├─ Conversation.addAssistantMessage(...)
        └─ ConversationRepository.save(...)          # OCC vía @Version
```

## Modelo de dominio

### `Conversation`

Agregado raíz. Referencia al usuario por identidad (`UserId`), no modela un agregado `User`.

| Campo | Descripción |
|---|---|
| `id` | `ConversationId` (UUID) |
| `userId` | Dueño de la conversación |
| `title` | Título (por defecto "Nueva conversación"; el dominio admite hasta 120 caracteres, la API limita a 30) |
| `status` | `ACTIVE` o `CLOSED` |
| `createdAt` / `updatedAt` | Auditoría |
| `lastUserMessageAt` | Último mensaje **del usuario**; único reloj de inactividad |
| `nudgeSentAt` | Recordatorio enviado en el ciclo actual |
| `closedAt` | Momento del cierre |
| `messages` | Historial de mensajes |
| `version` | Versión para control de concurrencia optimista |

### `Message`

| Campo | Descripción |
|---|---|
| `id` | `MessageId` (UUID) |
| `role` | `USER`, `ASSISTANT`, `SYSTEM` |
| `kind` | `CHAT`, `NUDGE`, `FAREWELL`, `SYSTEM` |
| `content` | Texto no vacío (se recorta) |
| `createdAt` | Instante UTC |

### Ciclo de vida e inactividad

```
ACTIVE --(12 min sin mensaje del usuario, sin nudge)--> ACTIVE + mensaje NUDGE
ACTIVE --(15 min sin mensaje del usuario)-------------> CLOSED + mensaje FAREWELL
ACTIVE --(mensaje del usuario)------------------------> ACTIVE, reloj reiniciado
CLOSED --(cualquier mensaje)--------------------------> 409 Conflict
```

- La inactividad se mide con `lastUserMessageAt`, **nunca** con `updatedAt`.
- Una conversación sin mensajes del usuario se ignora.
- El recordatorio se envía una vez por ciclo; un mensaje del usuario inicia un ciclo nuevo.
- Si el job estuvo caído y ya pasaron los 15 minutos, se cierra directamente sin recordatorio.

Ver [ADR-0006](docs/adr/0006-recordatorio-y-cierre-por-inactividad.md) y
[ADR-0007](docs/adr/0007-mecanismo-timers-db-polling.md).

## API REST

Base: `http://localhost:8080/api/v1/conversations`

Todas las peticiones requieren el header:

```
X-User-Id: <uuid>
```

> **Importante:** este header es temporal, mientras no hay autenticación. En producción el
> `userId` debe salir del token/principal, nunca del cliente. Ver
> [ADR-0005](docs/adr/0005-conversacion-por-usuario.md).

### Endpoints

| Método | Ruta | Descripción | Códigos |
|---|---|---|---|
| `GET` | `/api/v1/conversations` | Lista las conversaciones del usuario | `200` |
| `POST` | `/api/v1/conversations` | Crea (o devuelve) la conversación activa | `201`, `400`, `409` |
| `GET` | `/api/v1/conversations/{id}` | Detalle con historial de mensajes | `200`, `404` |
| `POST` | `/api/v1/conversations/{id}/messages` | Envía un mensaje y obtiene la respuesta | `201`, `400`, `404`, `409` |

### Ejemplos

Crear una conversación (el body es opcional):

```bash
curl -i -X POST http://localhost:8080/api/v1/conversations \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111" \
  -d '{"title": "Consultas sobre Spring AI"}'
```

Si el usuario ya tiene una conversación `ACTIVE`, devuelve esa en lugar de crear otra.

Enviar un mensaje:

```bash
curl -i -X POST http://localhost:8080/api/v1/conversations/<conversationId>/messages \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111" \
  -d '{"content": "Hola, ¿qué es Domain-Driven Design?"}'
```

Obtener una conversación:

```bash
curl http://localhost:8080/api/v1/conversations/<conversationId> \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111"
```

### Respuestas de ejemplo

`POST /conversations/{id}/messages` (`201 Created`):

```json
{
  "conversationId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "userMessage": {
    "id": "5f2b...",
    "role": "USER",
    "kind": "CHAT",
    "content": "Hola, ¿qué es Domain-Driven Design?",
    "createdAt": "2026-12-03T10:15:30Z"
  },
  "assistantMessage": {
    "id": "8c91...",
    "role": "ASSISTANT",
    "kind": "CHAT",
    "content": "DDD es un enfoque de diseño de software...",
    "createdAt": "2026-12-03T10:15:31Z"
  }
}
```

### Errores

Los errores usan `application/problem+json` (`ProblemDetail`):

| Situación | HTTP |
|---|---|
| Request inválido, header faltante o UUID mal formado | `400 Bad Request` |
| Conversación inexistente o de otro usuario | `404 Not Found` |
| Conversación `CLOSED` | `409 Conflict` |
| Modificación concurrente (OCC) | `409 Conflict` |

### OpenAPI / Swagger

Con la aplicación levantada:

- Swagger UI: <http://localhost:8080/swagger-ui/index.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>

También hay una colección de peticiones en [`collection-rest/`](collection-rest/) compatible
con API Ark. El entorno `Default` define `baseUrl`, `userId`, `otherUserId` y
`conversationId`.

## Configuración

Las propiedades viven en [`src/main/resources/application.properties`](src/main/resources/application.properties)
y usan variables de entorno con valores por defecto.

### Base de datos

| Variable | Default | Descripción |
|---|---|---|
| `SERVER_PORT` | `8080` | Puerto HTTP |
| `DB_HOST` | `localhost` | Host de PostgreSQL |
| `DB_PORT` | `52832` | Puerto de PostgreSQL |
| `DB_NAME` | `chatbotspringboot` | Nombre de la base |
| `DB_USER` | `artiku_local` | Usuario |
| `DB_PASSWORD` | `artiku_local_only` | Password |
| `JPA_DDL_AUTO` | `update` | Modo de Hibernate DDL |

### LLM (LM Studio)

| Variable | Default | Descripción |
|---|---|---|
| `LM_STUDIO_BASE_URL` | `http://localhost:1234/v1` | API compatible con OpenAI |
| `LM_STUDIO_API_KEY` | `lm-studio` | API key (LM Studio no la valida) |
| `LM_STUDIO_MODEL` | `google/gemma-4-e4b` | Modelo a usar |

### Inactividad

| Variable | Default | Descripción |
|---|---|---|
| `CONVERSATION_NUDGE_AFTER` | `12m` | Tiempo sin actividad para el recordatorio |
| `CONVERSATION_CLOSE_AFTER` | `15m` | Tiempo sin actividad para cerrar |
| `CONVERSATION_CHECK_INTERVAL` | `60s` | Intervalo del job (mínimo 10 s) |
| `CONVERSATION_BATCH_SIZE` | `100` | Conversaciones por lote |
| `CONVERSATION_NUDGE_MESSAGE` | `¿Necesitas ayuda con algo más?` | Texto del recordatorio |
| `CONVERSATION_FAREWELL_MESSAGE` | `Ha sido un placer ayudarte. ¡Hasta pronto!` | Texto de despedida |
| `CONVERSATION_SCHEDULING_ENABLED` | `true` | Activa/desactiva el scheduler |

Se valida al arrancar que `nudge-after < close-after`, que las duraciones sean positivas y que
`check-interval` sea de al menos 10 segundos.

> Los archivos `.properties` se leen como ISO-8859-1, por eso los valores con acentos
> (`¿`, `¡`, `á`) están escapados en Unicode (`\u00bf`, `\u00a1`, `\u00e1`).

## Cómo ejecutar

### Requisitos

- JDK 25. El build usa un toolchain de Java 25 y el plugin Foojay Resolver
  (`settings.gradle`), así que Gradle puede descargarlo automáticamente si no está instalado.
- PostgreSQL accesible (o ajustar variables de entorno)
- [LM Studio](https://lmstudio.ai/) con un modelo cargado y el servidor local escuchando en
  `http://localhost:1234/v1` (o apuntar `LM_STUDIO_BASE_URL` a otro proveedor compatible)

### Pasos

```bash
# 1. Levantar PostgreSQL (ejemplo con Docker)
docker run --name chatbot-postgres \
  -e POSTGRES_DB=chatbotspringboot \
  -e POSTGRES_USER=artiku_local \
  -e POSTGRES_PASSWORD=artiku_local_only \
  -p 52832:5432 -d postgres:16

# 2. Arrancar LM Studio en modo servidor (puerto 1234) y cargar un modelo

# 3. Ejecutar la aplicación
./gradlew bootRun
```

La API queda disponible en `http://localhost:8080`.

Con `JPA_DDL_AUTO=update`, Hibernate crea/actualiza las tablas automáticamente. Si ya tenés
datos de una versión anterior, ejecutá primero
[`docs/migrations/001-conversations-por-usuario.sql`](docs/migrations/001-conversations-por-usuario.sql).

### Build

```bash
./gradlew build          # compila y corre los tests
./gradlew bootJar        # genera el jar ejecutable en build/libs/
```

## Tests

```bash
./gradlew test
```

- Los tests usan **H2 en modo PostgreSQL** (`src/test/resources/application.properties`), así
  que no necesitan base externa.
- Las llamadas al LLM se mockean en los tests de integración.
- `Clock` se inyecta y se fija con `Clock.fixed(...)` para que la lógica de tiempo sea
  determinista.
- Cobertura actual: dominio (`Conversation`, `InactivityPolicy`), servicios de aplicación,
  controller, scheduler y properties.

## Base de datos

El esquema lo genera Hibernate (`ddl-auto=update`). Tablas principales:

### `conversations`

| Columna | Tipo | Notas |
|---|---|---|
| `id` | UUID | PK |
| `user_id` | UUID | Dueño |
| `active_user_id` | UUID | `UNIQUE`; igual a `user_id` si está `ACTIVE`, `NULL` si `CLOSED` |
| `title` | VARCHAR(120) | |
| `status` | VARCHAR(20) | `ACTIVE` / `CLOSED` |
| `created_at`, `updated_at` | TIMESTAMP | UTC |
| `last_user_message_at` | TIMESTAMP | Reloj de inactividad |
| `nudge_sent_at` | TIMESTAMP | |
| `closed_at` | TIMESTAMP | |
| `version` | BIGINT | `@Version` (OCC) |

Índice: `idx_conversations_status_last_user_message (status, last_user_message_at)`.

La columna `active_user_id` con `UNIQUE` permite muchas filas `NULL` pero una sola `ACTIVE`
por usuario, y funciona igual en PostgreSQL y H2. En producción también es válido un índice
parcial:

```sql
CREATE UNIQUE INDEX uq_active_conversation_per_user
ON conversations (user_id)
WHERE status = 'ACTIVE';
```

### `messages`

| Columna | Tipo | Notas |
|---|---|---|
| `id` | UUID | PK |
| `conversation_id` | UUID | FK a `conversations` |
| `role` | VARCHAR(20) | `USER` / `ASSISTANT` / `SYSTEM` |
| `kind` | VARCHAR(20) | `CHAT` / `NUDGE` / `FAREWELL` / `SYSTEM` |
| `content` | TEXT | |
| `created_at` | TIMESTAMP | UTC |

## Decisiones de arquitectura

Las decisiones y su justificación están en [`docs/adr/`](docs/adr/README.md):

| ADR | Tema | Estado |
|---|---|---|
| [0001](docs/adr/0001-arquitectura-hexagonal-ddd.md) | Arquitectura hexagonal con DDD táctico | Accepted |
| [0002](docs/adr/0002-puertos-devuelven-output-models.md) | Puertos devuelven output models | Proposed |
| [0003](docs/adr/0003-politica-de-fallo-llamada-llm.md) | Política de fallo de la llamada al LLM | Proposed |
| [0004](docs/adr/0004-concurrencia-optimista.md) | Concurrencia optimista en `Conversation` | Accepted |
| [0005](docs/adr/0005-conversacion-por-usuario.md) | Conversación por usuario y ciclo ACTIVE/CLOSED | Accepted |
| [0006](docs/adr/0006-recordatorio-y-cierre-por-inactividad.md) | Recordatorio y cierre por inactividad | Accepted |
| [0007](docs/adr/0007-mecanismo-timers-db-polling.md) | Polling a base de datos cada 60 s | Accepted |
| [0008](docs/adr/0008-inyeccion-mensajes-invocacion-directa.md) | Inyección de mensajes sin eventos de dominio | Accepted |
| [0009](docs/adr/0009-reclamo-candidatas-occ.md) | OCC suficiente; `SKIP LOCKED` diferido | Accepted |

## Limitaciones conocidas y roadmap

- **Autenticación pendiente.** El `userId` se toma del header `X-User-Id`. En producción debe
  venir del token/principal.
- **Política de fallo del LLM sin implementar.** Si la llamada al LLM falla, el mensaje del
  usuario no se persiste y un reintento vuelve a llamar al modelo. Ver
  [ADR-0003](docs/adr/0003-politica-de-fallo-llamada-llm.md) (Propuesto).
- **Los puertos devuelven agregados de dominio.** Ver
  [ADR-0002](docs/adr/0002-puertos-devuelven-output-models.md) (Propuesto).
- **Sin entrega push.** Los mensajes automáticos se persisten y el cliente los ve al consultar
  la conversación. Un WebSocket/SSE requeriría un outbox.
- **Corrección del job ante múltiples instancias** garantizada por OCC, no por `SKIP LOCKED`.
  Ver [ADR-0009](docs/adr/0009-reclamo-candidatas-occ.md).

---

## Licencia

Este repositorio no declara una licencia todavía. Si se va a distribuir, conviene añadir un
archivo `LICENSE`.
