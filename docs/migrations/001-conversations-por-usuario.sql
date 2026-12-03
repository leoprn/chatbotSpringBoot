-- Migración de la demo: conversaciones por usuario y ciclo de vida ACTIVE/CLOSED.
-- Ejecutar una vez antes de arrancar la versión nueva contra una base con datos previos.
-- Es idempotente: se puede volver a ejecutar sin efectos adicionales.
--
-- Nota: las conversaciones previas no tienen dueño. Se les asigna como userId su propio id
-- (un UUID válido y único) para no inventar un usuario compartido ni violar la restricción
-- UNIQUE (active_user_id). Quedan ACTIVE, pero sin last_user_message_at, así que el job de
-- inactividad las ignora hasta que reciban un mensaje.

BEGIN;

-- 1. El estado ARCHIVED pasa a CLOSED y el check constraint admite el nuevo valor.
ALTER TABLE conversations DROP CONSTRAINT IF EXISTS conversations_status_check;
UPDATE conversations
SET status = 'CLOSED',
    closed_at = COALESCE(closed_at, now())
WHERE status = 'ARCHIVED';
ALTER TABLE conversations
    ADD CONSTRAINT conversations_status_check CHECK (status IN ('ACTIVE', 'CLOSED'));

-- 2. Columnas nuevas.
ALTER TABLE conversations ADD COLUMN IF NOT EXISTS user_id UUID;
ALTER TABLE conversations ADD COLUMN IF NOT EXISTS version BIGINT;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS kind VARCHAR(20);

-- 3. Backfill de filas previas.
UPDATE conversations SET user_id = id WHERE user_id IS NULL;
UPDATE conversations
SET active_user_id = CASE WHEN status = 'ACTIVE' THEN user_id ELSE NULL END
WHERE active_user_id IS NULL;
UPDATE conversations SET version = 0 WHERE version IS NULL;
UPDATE messages SET kind = 'CHAT' WHERE kind IS NULL;

ALTER TABLE conversations ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE conversations ALTER COLUMN version SET NOT NULL;
ALTER TABLE messages ALTER COLUMN kind SET NOT NULL;

-- 4. Índice del job de inactividad.
CREATE INDEX IF NOT EXISTS idx_conversations_status_last_user_message
    ON conversations (status, last_user_message_at);

COMMIT;
