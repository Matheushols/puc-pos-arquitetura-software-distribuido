-- Section 21.5: one PostgreSQL container for the local environment, one database and one user per service.
-- No service can connect to another one's database. In production each service has its own instance.
\set senha `echo "$TRILHA_DB_PASSWORD"`

CREATE USER keycloak          PASSWORD :'senha';
CREATE USER svc_assinaturas   PASSWORD :'senha';
CREATE USER svc_aprendizado   PASSWORD :'senha';
CREATE USER svc_certificados  PASSWORD :'senha';
CREATE USER svc_avaliacoes    PASSWORD :'senha';
CREATE USER svc_repasses      PASSWORD :'senha';

CREATE DATABASE keycloak            OWNER keycloak;
CREATE DATABASE trilha_assinaturas  OWNER svc_assinaturas;
CREATE DATABASE trilha_aprendizado  OWNER svc_aprendizado;
CREATE DATABASE trilha_certificados OWNER svc_certificados;
CREATE DATABASE trilha_avaliacoes   OWNER svc_avaliacoes;
CREATE DATABASE trilha_repasses     OWNER svc_repasses;

REVOKE CONNECT ON DATABASE keycloak, trilha_assinaturas, trilha_aprendizado,
       trilha_certificados, trilha_avaliacoes, trilha_repasses FROM PUBLIC;

GRANT CONNECT ON DATABASE keycloak            TO keycloak;
GRANT CONNECT ON DATABASE trilha_assinaturas  TO svc_assinaturas;
GRANT CONNECT ON DATABASE trilha_aprendizado  TO svc_aprendizado;
GRANT CONNECT ON DATABASE trilha_certificados TO svc_certificados;
GRANT CONNECT ON DATABASE trilha_avaliacoes   TO svc_avaliacoes;
GRANT CONNECT ON DATABASE trilha_repasses     TO svc_repasses;
