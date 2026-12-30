-- Sem coluna de "sim ou não": a tarefa está bloqueada quando tem motivo.
ALTER TABLE tarefa ADD COLUMN motivo_bloqueio VARCHAR(500);
