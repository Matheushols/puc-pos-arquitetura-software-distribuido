\set senha `echo "$AVAL_DB_PASSWORD"`

-- Temporal: its two databases are created here; auto-setup only creates the schema (SKIP_DB_CREATE in Compose)
CREATE USER temporal PASSWORD :'senha';
CREATE DATABASE temporal            OWNER temporal;
CREATE DATABASE temporal_visibility OWNER temporal;

CREATE USER svc_solicitacoes PASSWORD :'senha';
CREATE USER svc_clientes     PASSWORD :'senha';
CREATE USER svc_credito      PASSWORD :'senha';
CREATE USER svc_contratos    PASSWORD :'senha';
CREATE USER svc_pagamentos   PASSWORD :'senha';
CREATE USER svc_infra        PASSWORD :'senha';

CREATE DATABASE aval_solicitacoes OWNER svc_solicitacoes;
CREATE DATABASE aval_clientes     OWNER svc_clientes;
CREATE DATABASE aval_credito      OWNER svc_credito;
CREATE DATABASE aval_contratos    OWNER svc_contratos;
CREATE DATABASE aval_pagamentos   OWNER svc_pagamentos;
CREATE DATABASE aval_infra        OWNER svc_infra;

-- One database per service: no service user can open another service's database.
REVOKE CONNECT ON DATABASE aval_solicitacoes, aval_clientes, aval_credito,
       aval_contratos, aval_pagamentos, aval_infra, temporal, temporal_visibility FROM PUBLIC;
