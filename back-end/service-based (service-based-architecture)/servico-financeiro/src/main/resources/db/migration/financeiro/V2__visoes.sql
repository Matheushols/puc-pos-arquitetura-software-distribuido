-- Read contracts published to the other services (section 8.3).

-- One row per student that has monthly fees. Blocked while a block is open (RN19, RN20).
CREATE VIEW vw_bloqueio AS
SELECT a.aluno_id,
       b.id IS NOT NULL AS bloqueado,
       b.inicio AS desde
FROM (SELECT DISTINCT aluno_id FROM mensalidade) a
LEFT JOIN bloqueio_financeiro b ON b.aluno_id = a.aluno_id AND b.fim IS NULL;

-- Up to date: no fee past its grace day (RN04 freezes only students up to date; RN12 warns at the turnstile).
CREATE VIEW vw_aluno_em_dia AS
SELECT aluno_id,
       bool_and(status <> 'ATRASADA') AS em_dia
FROM mensalidade
GROUP BY aluno_id;

GRANT SELECT ON vw_bloqueio TO svc_aulas, svc_acesso;
GRANT SELECT ON vw_aluno_em_dia TO svc_matriculas, svc_acesso;
