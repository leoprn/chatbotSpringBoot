# ADR-0009: Reclamo de candidatas: OCC suficiente en v1, `SKIP LOCKED` diferido

- **Estado**: Accepted
- **Fecha**: 2026-12-02
- **Decisores**: equipo de `chatbotSpringBoot`

## Contexto

[ADR-0007](0007-mecanismo-timers-db-polling.md) propone reclamar las candidatas con `SELECT ... FOR UPDATE SKIP LOCKED` para que dos instancias no procesen la misma conversación.

La implementación de la v1 usa dos consultas indexadas (`findNudgeCandidates` y `findCloseCandidates`) y guarda cada conversación en su propia transacción. No mantiene un lock entre la lectura y el guardado, ni reclama filas con `SKIP LOCKED`.

La pregunta es si eso es correcto o si deja una ventana de duplicados.

## Decisión

1. **La corrección la garantiza OCC (ADR-0004), no el lock.** Si dos instancias leen la misma conversación y ambas intentan guardar, solo una gana; la otra recibe un conflicto de versión y lo cuenta como `conflict`.

2. **No se implementa `SKIP LOCKED` en la v1.** Es una optimización de throughput, no un requisito de corrección.

3. El caso de uso procesa cada conversación en su propia transacción. Un conflicto de una conversación no aborta el lote.

4. Las consultas siguen acotadas con índice `(status, last_user_message_at)`, `ORDER BY last_user_message_at` y `LIMIT batchSize`.

5. Si aparecen varias instancias o lotes grandes, se añade el reclamo:

   - `FOR UPDATE SKIP LOCKED` en una transacción corta que marca las filas como reclamadas, o
   - `UPDATE ... RETURNING` con un `claimed_at`/`claimed_by` y un barrido de reclamos vencidos.

   En ambos casos, la transacción de reclamo no debe abarcar el procesamiento completo.

## Por qué

- Con OCC, el peor caso es trabajo duplicado: dos instancias calculan el mismo `nudge`, una guarda y la otra descarta. No hay dos mensajes `NUDGE` ni dos `FAREWELL`.
- `SKIP LOCKED` agrega complejidad transaccional y una columna de reclamo. No se justifica con una sola instancia y lotes de 100.
- La ventana de duplicado es corta y el conflicto ya está instrumentado en `InactivityReport.conflicts`.

## Consecuencias

Positivas:

- Implementación simple, sin locks largos ni estados de reclamo que limpiar.
- La corrección no depende del motor de base de datos: funciona igual en H2 y Postgres.
- Los conflictos son visibles en las métricas del job.

Negativas:

- Con varias instancias hay trabajo duplicado y llamadas de guardado que fallan.
- El `conflicts` puede subir sin que haya un error real; hay que leerlo como contención, no como fallo.
- Si el lote crece mucho, el desperdicio se vuelve relevante.

## Cuándo revisar esta decisión

- Se despliega más de una instancia del scheduler.
- `conflicts` deja de ser esporádico.
- El lote de candidatas crece hasta volver costoso el trabajo duplicado.
- Se necesita garantizar que cada conversación se procese una sola vez por tick, no solo que el resultado sea idempotente.
