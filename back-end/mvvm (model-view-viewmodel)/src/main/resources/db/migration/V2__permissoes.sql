-- Section 8.4: the application connects with its own user, which may insert audit events but never change or
-- remove them. The migrations run as the owner of the tables; the application user is created beforehand
-- (docker/db/init in the Compose file, an init script in the tests).

GRANT SELECT, INSERT, UPDATE ON usuario, paciente, consultorio, atendimento, triagem, reclassificacao, chamada
    TO ${usuarioAplicacao};

GRANT SELECT, INSERT ON evento_auditoria TO ${usuarioAplicacao};
GRANT USAGE ON SEQUENCE evento_auditoria_id_seq TO ${usuarioAplicacao};
