-- In Docker Compose the logins already exist (docker/db/init). Elsewhere, such as in tests, they are created without login.
do $$
declare
    nome text;
begin
    foreach nome in array array['coleta', 'laboratorio', 'transformacao', 'qualidade', 'pagamento'] loop
        if not exists (select from pg_roles where rolname = nome) then
            execute format('create role %I nologin', nome);
        end if;
    end loop;
end
$$;

create schema operacional;
create schema qualidade;
create schema analitico;

-- dbt creates and replaces the models, so its role owns the schema.
alter schema analitico owner to transformacao;

grant usage on schema operacional to coleta, laboratorio, transformacao, qualidade, pagamento;
grant usage on schema qualidade to qualidade, pagamento;
grant usage on schema analitico to qualidade, pagamento;
