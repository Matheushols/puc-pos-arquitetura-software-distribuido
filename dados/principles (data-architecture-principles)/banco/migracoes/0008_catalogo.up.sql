-- The catalog keeps metadata, never data: its role sees the structure and the quality results, and cannot read any row
-- of the business tables.
do $$
begin
    if not exists (select from pg_roles where rolname = 'catalogo') then
        create role catalogo nologin;
    end if;
end
$$;

grant usage on schema operacional, analitico, qualidade to catalogo;
grant select on qualidade.execucao, qualidade.resultado to catalogo;
