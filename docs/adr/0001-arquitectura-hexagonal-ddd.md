# ADR-0001: Arquitectura hexagonal con DDD táctico por bounded context

- **Estado**: Accepted
- **Fecha**: 2026-12-02
- **Actualizado**: 2026-12-03 — se añaden el fundamento bibliográfico y la trazabilidad de la estructura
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

## Fundamento: por qué esta arquitectura y por qué se describió así

La decisión combina dos tradiciones que se complementan:

1. **DDD estratégico** (Evans, Fowler, Vernon): dividir el sistema en *bounded contexts*
   con un modelo y un lenguaje propio.
2. **DDD táctico** (Evans, Vernon): modelar el agregado, los value objects y las reglas de
   negocio dentro del contexto.
3. **Arquitectura hexagonal / Ports & Adapters** (Cockburn): aislar ese núcleo del framework
   mediante puertos y adaptadores, invirtiendo la dirección de las dependencias.

DDD no impone una estructura de carpetas. La organización concreta se eligió para que la
dirección de dependencias sea verificable y para que el dominio pueda testearse sin Spring,
sin base de datos y sin el proveedor de LLM. Esa es la misma motivación que Cockburn describe
en el artículo original: poder ejecutar la aplicación sin UI y sin base de datos, y sustituir
cada tecnología externa por un adaptador.

### 1. Bounded context (DDD estratégico)

Evans introduce los *bounded contexts* en la parte IV de *Domain-Driven Design* (Strategic
Design). La idea es que un modelo único para todo el negocio deja de ser viable a medida que
crece: distintas áreas usan el mismo término con significados distintos. Fowler resume el
patrón y lo enlaza explícitamente con los capítulos 2 y 3 de *Implementing Domain-Driven
Design* de Vernon.

En este proyecto hay un solo bounded context, `conversation`, porque el alcance actual es
uno solo: gestionar conversaciones y mensajes contra un LLM. Si mañana aparecen, por ejemplo,
`billing` o `identity`, cada uno tendría su propio árbol `domain/application/infrastructure`
y se comunicarían por puertos o eventos, no compartiendo el modelo.

### 2. DDD táctico (agregado y value objects)

- `Conversation` es el **agregado raíz**: protege las invariantes (no agregar mensajes a una
  conversación `CLOSED`, una sola conversación activa por usuario, coherencia entre estado y
  `closedAt`). Las reglas viven en el agregado, no en el controller ni en el repositorio.
- `ConversationId`, `UserId`, `MessageId` y `ConversationTitle` son **value objects**: validan
  en su constructor y evitan que un `String` o un `UUID` suelto circule por el sistema.
- `Message` es una entidad interna del agregado, no otro agregado raíz.
- Las excepciones (`ConversationClosedException`, `InvalidConversationException`) expresan
  reglas de negocio, no errores técnicos.

Esta separación es la que Evans llama *tactical design* y la que Vernon desarrolla en
*Implementing Domain-Driven Design*. El agregado concentra el comportamiento y deja el
servicio de aplicación como orquestador.

### 3. Hexagonal / Ports & Adapters (Cockburn)

Cockburn plantea una asimetría **dentro/fuera** en lugar de una pila de capas:

- El núcleo de la aplicación no conoce la UI, la base de datos ni el proveedor de LLM.
- Cada conversación con el exterior ocurre a través de un **puerto** con un contrato estable.
- Cada tecnología concreta es un **adaptador** que implementa ese puerto.

En el proyecto:

| Concepto | Implementación |
|---|---|
| Puerto de entrada (driving) | `CreateConversationUseCase`, `SendMessageUseCase`, `GetConversationUseCase`, `ListConversationsUseCase`, `ProcessInactivityUseCase` |
| Adaptador de entrada | `ConversationController` (HTTP) y `ConversationInactivityScheduler` (`@Scheduled`) |
| Puerto de salida (driven) | `ConversationRepository`, `LlmChatPort` |
| Adaptador de salida | `PostgresConversationRepositoryAdapter`, `SpringAiChatAdapter` |
| Núcleo | `Conversation`, `Message`, `InactivityPolicy` |

La regla de dependencias es una aplicación del **Dependency Inversion Principle**: el núcleo
define la interfaz que necesita (`ConversationRepository`, `LlmChatPort`) y la infraestructura
la implementa. Por eso los puertos de salida viven en `domain/port/out`: expresan necesidades
del dominio, no de la base de datos ni del LLM.

Cockburn también señala que los casos de uso deben escribirse en el borde interno de la
aplicación, sin conocimiento de la tecnología externa. Eso explica por qué los servicios de
aplicación reciben `Command`/`Result` y por qué el controller no contiene lógica de negocio:
solo traduce HTTP → comando y resultado → respuesta.

### 4. Por qué esta organización concreta de carpetas (BuckPal)

La estructura `application/port/in` con el `Command` junto al puerto, `application/service`
para la implementación y `adapter/in` / `adapter/out` para la infraestructura sigue el
ejemplo **BuckPal** de Tom Hombergs, que acompaña su libro *Get Your Hands Dirty on Clean
Architecture* y su artículo *Hexagonal Architecture with Java and Spring*.

Del ejemplo de Hombergs se tomaron:

- Un **puerto de entrada por caso de uso**, con su `Command` como parte del contrato, en lugar
  de un service genérico con muchos métodos.
- El **caso de uso como interfaz** y su implementación en un servicio separado.
- Los **adaptadores web y de persistencia** fuera del núcleo, con mapeo explícito entre
  dominio y DTO/entidad.
- La idea de ensamblar la aplicación en un **composition root** de infraestructura.

Diferencias deliberadas con BuckPal:

| Aspecto | BuckPal | Este proyecto | Motivo |
|---|---|---|---|
| Puertos de salida | `application/port/out` | `domain/port/out` | Se interpreta que la necesidad nace del dominio; además el dominio queda autocontenido. |
| Cableado de beans | `@Component`/`@Service` en las clases | `@Bean` en `infrastructure/config` | Mantiene `application` y `domain` libres de anotaciones de Spring y facilita testear con constructores. |
| Persistencia | Adaptador propio con puertos por operación | Un `ConversationRepository` + Spring Data JPA | El agregado se guarda completo; menos puertos y mapeo más simple para este alcance. |
| Validación de comandos | En el constructor del `Command` (Bean Validation) | En el DTO HTTP y en los constructores del dominio | Evita que `application` dependa de Jakarta Validation y separa validación de transporte de invariantes de dominio. |

Hombergs advierte que esta arquitectura es un costo que se justifica cuando hay reglas de
negocio ricas; para un CRUD simple es sobreingeniería. Esa advertencia es la misma que
Khononov hace para subdominios de soporte y la que se registra como pregunta abierta en este
ADR.

### 5. Relación con Onion y Clean Architecture

Onion (Palermo, 2008) y Clean Architecture (Martin, 2012) comparten con Hexagonal la regla de
dependencias hacia adentro y la inversión de dependencias en los bordes. Se eligió el vocabulario
de **puertos y adaptadores** porque describe mejor la simetría entre el adaptador HTTP y el de
persistencia, y porque el layout de BuckPal ofrece un ejemplo concreto y verificable en Java y
Spring. No se adoptó la separación en cuatro círculos de Clean Architecture porque añade
ceremonia sin cambiar la regla de dependencias que ya se aplica.

## Fuentes y lecturas recomendadas

### DDD

1. Evans, E. (2003). *Domain-Driven Design: Tackling Complexity in the Heart of Software*.
   Addison-Wesley. ISBN 978-0-321-12521-7.
   <https://www.domainlanguage.com/ddd/>
2. Evans, E. *DDD Reference* (resumen de patrones tácticos y estratégicos).
   <https://www.domainlanguage.com/ddd/reference/>
3. Fowler, M. (2014). *Bounded Context*.
   <https://martinfowler.com/bliki/BoundedContext.html>
4. Vernon, V. (2013). *Implementing Domain-Driven Design*. Addison-Wesley.
   ISBN 978-0-321-83457-7. Especialmente cap. 2–3 (bounded contexts y context maps) y
   cap. 14 (llevar estado a la presentación).
5. Vernon, V. (2016). *Domain-Driven Design Distilled*. Addison-Wesley.
   ISBN 978-0-13-443442-1.
6. Khononov, V. (2021). *Learning Domain-Driven Design*. O'Reilly.
   ISBN 978-1-098-10013-1.
   <https://www.oreilly.com/library/view/learning-domain-driven-design/9781098100124/>
7. Khononov, V. (2024). *Balancing Coupling in Software Design*. Addison-Wesley.
   Útil para evaluar el costo de acoplamiento entre contextos y capas.

### Hexagonal, Onion y Clean Architecture

8. Cockburn, A. (2005). *Hexagonal Architecture (Ports & Adapters)*.
   <https://alistair.cockburn.us/hexagonal-architecture/>
9. Cockburn, A. y Garrido de Paz, J. M. *Hexagonal Architecture Explained*.
10. Hombergs, T. (2023). *Get Your Hands Dirty on Clean Architecture* (2.ª ed.).
    <https://leanpub.com/get-your-hands-dirty-on-clean-architecture>
11. Hombergs, T. (2019). *Hexagonal Architecture with Java and Spring*.
    <https://reflectoring.io/spring-hexagonal/>
12. BuckPal, código de ejemplo de Hombergs.
    <https://github.com/thombergs/buckpal>
13. Palermo, J. (2008). *The Onion Architecture*.
    <https://jeffreypalermo.com/2008/07/the-onion-architecture-part-1/>
14. Martin, R. C. (2012). *The Clean Architecture*.
    <https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html>
15. Fowler, M. (2015). *PresentationDomainDataLayering*.
    <https://martinfowler.com/bliki/PresentationDomainDataLayering.html>

### Sobre el layout de carpetas

16. Hombergs, T. *BuckPal*: estructura `application/port/in`, `application/port/out`,
    `application/service`, `adapter/in`, `adapter/out` y `domain`.
17. Pregunta abierta de este ADR: si `conversation` es un subdominio de soporte, Khononov
    recomienda simplificar hacia capas o transaction script. La arquitectura actual se
    justifica solo si la lógica de conversaciones sigue siendo parte del core del producto.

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
