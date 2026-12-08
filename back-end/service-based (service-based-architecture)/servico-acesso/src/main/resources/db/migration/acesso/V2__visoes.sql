-- Everything the turnstile decision needs, in one read and with no call to another service (section 8.3).
-- Only id, first name and card leave the common schema: no CPF or phone (LGPD).
CREATE VIEW vw_situacao_acesso AS
SELECT a.id                             AS aluno_id,
       split_part(a.nome, ' ', 1)       AS primeiro_nome,
       a.codigo_carteirinha,
       m.status                         AS status_matricula,
       m.abrangencia,
       m.faixa_horario,
       CASE
           WHEN m.abrangencia = 'REDE' THEN (SELECT array_agg(u.id ORDER BY u.id) FROM comum.unidade u)
           WHEN m.abrangencia = 'UNIDADE' THEN ARRAY[m.unidade_base_id]
       END                              AS unidades_permitidas,
       COALESCE(b.bloqueado, FALSE)     AS bloqueado_financeiro,
       COALESCE(e.em_dia, TRUE)         AS em_dia
FROM comum.aluno a
LEFT JOIN matriculas.vw_matricula_vigente m ON m.aluno_id = a.id
LEFT JOIN financeiro.vw_bloqueio b ON b.aluno_id = a.id
LEFT JOIN financeiro.vw_aluno_em_dia e ON e.aluno_id = a.id;

-- Allowed passes, published for Financeiro's report RF15.
CREATE VIEW vw_passagens_liberadas AS
SELECT p.aluno_id, c.unidade_id, p.ocorrida_em
FROM passagem p
JOIN catraca c ON c.id = p.catraca_id
WHERE p.decisao = 'LIBERADA';

GRANT SELECT ON vw_passagens_liberadas TO svc_financeiro;
