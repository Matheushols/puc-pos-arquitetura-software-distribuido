-- Section 8.4. The state of the request lives in the process; this table keeps who asked and where it runs.
CREATE TABLE pedido (
    id              uuid PRIMARY KEY,
    cpf_hash        char(64)       NOT NULL,
    valor           numeric(12, 2) NOT NULL,
    prazo           integer        NOT NULL,
    workflow_id     varchar(100)   NOT NULL,
    run_id          varchar(100),
    situacao_resumo varchar(30)    NOT NULL,
    finalizado      boolean        NOT NULL,
    criado_em       timestamptz    NOT NULL,
    atualizado_em   timestamptz    NOT NULL
);

-- RN02: one open request per CPF. The workflow id per CPF enforces the same in the engine.
CREATE UNIQUE INDEX pedido_aberto_por_cpf ON pedido (cpf_hash) WHERE NOT finalizado;
CREATE UNIQUE INDEX pedido_execucao ON pedido (workflow_id, run_id);
