# ADR-0001: Arquitectura hexagonal con DDD táctico por bounded context

- **Estado**: Accepted
- **Fecha**: 2026-12-02
- **Decisores**: equipo de `chatbotSpringBoot`

## Contexto

Se pidió implementar DDD. El proyecto es una API Spring Boot con un único bounded context, `conversation`, que gestiona conversaciones y mensajes contra un LLM.

DDD no prescribe estructura de carpetas. Hay que elegir una organización concreta y una dirección de dependencias.

## Decisión

Organizar el código por **bounded context** (`conversation`) y, dentro de cada uno, por capas:

```
conversation/
  domain/          modelo, value objects, excepciones y puertos de salida
  application/     puertos de entrada + servicios de aplicación
  infrastructure/  adaptadores de entrada/salida y configuración de beans
```

Reglas:

- La dirección de dependencias es `infrastructure → application → domain`. El dominio no importa Spring, Jakarta ni Swagger.
- Los puertos de salida (repositorio, LLM) viven en `domain/port/out` porque expresan necesidades del dominio.
- Los puertos de entrada viven en `application/port/in`. Los `Command` y `Result` se colocan junto a su puerto porque forman parte de su contrato, no son DTOs HTTP.
- Los DTOs HTTP (`*Request`, `*Response`) viven en el adaptador web, con sus anotaciones de validación y OpenAPI.
- El cableado de los servicios de aplicación se hace en `infrastructure/config`, no con `@Service` en la capa de aplicación.

La estructura `application/port/in` + `Command` junto al caso de uso proviene de la arquitectura hexagonal de Cockburn y del layout de referencia de Tom Hombergs (BuckPal). **No** proviene de Khononov ni de Vernon, que no prescriben subcarpetas.

## Consecuencias

Positivas:

- El dominio es testeable sin base de datos ni framework.
- Se puede cambiar Postgres o el proveedor de LLM sin tocar el dominio.
- El bounded context queda aislado y se puede extraer a un servicio si hace falta.

Negativas:

- Más mapeo entre capas que un CRUD con transaction script.
- Si `conversation` resulta ser un subdominio de soporte (lógica simple y estable), esta arquitectura está sobreingenierizada. Según el árbol de decisión de Khononov, un subdominio de soporte se resuelve con transaction script o active record y arquitectura por capas.

## Alternativas consideradas

- **Layered + transaction script**: más simple, menos aislamiento. Habría sido suficiente si el dominio fuese CRUD.
- **Clean Architecture con un caso de uso por clase**: equivalente en intención, con más ceremonia (input/output boundaries por caso de uso).
- **Paquetes por capa técnica** (`controllers`, `services`, `repositories`): descartado porque diluye la frontera del bounded context.

## Pregunta abierta

¿`conversation` es un core subdomain o un supporting subdomain? De la respuesta depende si esta arquitectura se mantiene o se simplifica. Queda pendiente de decidir con negocio.
