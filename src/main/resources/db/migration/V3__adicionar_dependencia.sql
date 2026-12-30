-- Uma tarefa pode esperar outra terminar. Se a outra for excluída, a ligação some e a tarefa continua.
ALTER TABLE tarefa ADD COLUMN depende_de_id BIGINT;
ALTER TABLE tarefa ADD CONSTRAINT fk_tarefa_depende_de
    FOREIGN KEY (depende_de_id) REFERENCES tarefa (id) ON DELETE SET NULL;

CREATE INDEX idx_tarefa_depende_de ON tarefa (depende_de_id);
