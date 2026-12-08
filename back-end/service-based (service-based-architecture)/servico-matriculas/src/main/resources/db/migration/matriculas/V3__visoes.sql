-- Read contract published to the other services (section 8.3). Columns may be added at any time;
-- removing or renaming one requires a vw_matricula_vigente_v2 beside this one (section 9.4).
CREATE VIEW vw_matricula_vigente AS
SELECT m.aluno_id,
       m.id AS matricula_id,
       m.status,
       m.plano_id,
       p.abrangencia,
       p.faixa_horario,
       m.unidade_base_id,
       p.valor_mensal,
       m.inicio,
       m.dia_vencimento,
       m.dias_congelados
FROM matricula m
JOIN plano p ON p.id = m.plano_id
WHERE m.status IN ('AGUARDANDO_COBRANCA', 'ATIVA', 'CONGELADA');

GRANT SELECT ON vw_matricula_vigente TO svc_aulas, svc_acesso, svc_financeiro;
