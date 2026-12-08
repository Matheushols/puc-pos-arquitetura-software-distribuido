-- Section 9.2: each service connects with its own user and only writes in the schemas it owns.
-- The passwords are for local use only: production replaces them with ALTER ROLE ... PASSWORD.
CREATE ROLE svc_matriculas LOGIN PASSWORD 'svc_matriculas';
CREATE ROLE svc_aulas      LOGIN PASSWORD 'svc_aulas';
CREATE ROLE svc_acesso     LOGIN PASSWORD 'svc_acesso';
CREATE ROLE svc_financeiro LOGIN PASSWORD 'svc_financeiro';

GRANT CONNECT ON DATABASE pulso TO svc_matriculas, svc_aulas, svc_acesso, svc_financeiro;

-- The owner is the only one with CREATE on the schema, so only its Flyway can add tables and views there.
ALTER SCHEMA comum      OWNER TO svc_matriculas;
ALTER SCHEMA matriculas OWNER TO svc_matriculas;
ALTER SCHEMA aulas      OWNER TO svc_aulas;
ALTER SCHEMA acesso     OWNER TO svc_acesso;
ALTER SCHEMA financeiro OWNER TO svc_financeiro;

-- USAGE only lets a reader name objects in the schema. It still needs SELECT on each one,
-- and owners grant SELECT only on the views they publish (in their own migrations).
GRANT USAGE ON SCHEMA comum      TO svc_aulas, svc_acesso, svc_financeiro;
GRANT USAGE ON SCHEMA matriculas TO svc_aulas, svc_acesso, svc_financeiro;
GRANT USAGE ON SCHEMA financeiro TO svc_matriculas, svc_aulas, svc_acesso;
GRANT USAGE ON SCHEMA acesso     TO svc_financeiro;

-- The common tables are the exception: every service reads them, only Matriculas writes.
ALTER DEFAULT PRIVILEGES FOR ROLE svc_matriculas IN SCHEMA comum
    GRANT SELECT ON TABLES TO svc_aulas, svc_acesso, svc_financeiro;
