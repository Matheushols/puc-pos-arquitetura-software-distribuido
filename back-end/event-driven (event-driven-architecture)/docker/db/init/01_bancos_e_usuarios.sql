-- One database and one user per service. No service reaches another service's database.
\set senha `echo "$VOLTA_DB_PASSWORD"`

CREATE USER svc_compras      PASSWORD :'senha';
CREATE USER svc_antifraude   PASSWORD :'senha';
CREATE USER svc_cashback     PASSWORD :'senha';
CREATE USER svc_carteira     PASSWORD :'senha';
CREATE USER svc_engajamento  PASSWORD :'senha';
CREATE USER svc_notificacoes PASSWORD :'senha';

CREATE DATABASE volta_compras      OWNER svc_compras;
CREATE DATABASE volta_antifraude   OWNER svc_antifraude;
CREATE DATABASE volta_cashback     OWNER svc_cashback;
CREATE DATABASE volta_carteira     OWNER svc_carteira;
CREATE DATABASE volta_engajamento  OWNER svc_engajamento;
CREATE DATABASE volta_notificacoes OWNER svc_notificacoes;

REVOKE CONNECT ON DATABASE volta_compras, volta_antifraude, volta_cashback,
       volta_carteira, volta_engajamento, volta_notificacoes FROM PUBLIC;
