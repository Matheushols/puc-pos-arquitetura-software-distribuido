CREATE TABLE notificacao (
    id            UUID PRIMARY KEY,
    usuario_id    UUID         NOT NULL,
    evento_id     UUID         NOT NULL,
    tipo          VARCHAR(40)  NOT NULL,
    mensagem      VARCHAR(300) NOT NULL,
    urgente       BOOLEAN      NOT NULL,
    criada_em     TIMESTAMPTZ  NOT NULL,
    agendada_para TIMESTAMPTZ  NOT NULL,
    enviada_em    TIMESTAMPTZ,
    -- RN16. One event may concern two users (the referral bonus), so the key includes the user.
    CONSTRAINT uq_notificacao_evento UNIQUE (evento_id, usuario_id)
);

CREATE INDEX ix_notificacao_a_enviar ON notificacao (agendada_para) WHERE enviada_em IS NULL;
CREATE INDEX ix_notificacao_usuario ON notificacao (usuario_id, criada_em);
