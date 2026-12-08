-- One schema per service (section 9.1). Owners are assigned in 02, once the service users exist.
CREATE SCHEMA comum;
CREATE SCHEMA matriculas;
CREATE SCHEMA aulas;
CREATE SCHEMA acesso;
CREATE SCHEMA financeiro;

-- Nobody but the administrator creates objects outside the five schemas.
REVOKE ALL ON SCHEMA public FROM PUBLIC;
REVOKE CREATE, TEMPORARY ON DATABASE pulso FROM PUBLIC;
