create table operacional.acesso_dado_pessoal (
    id          bigint generated always as identity primary key,
    produtor_id int         not null,
    usuario     varchar(60) not null,
    finalidade  varchar(120) not null,
    permitido   boolean     not null,
    quando      timestamptz not null default now()
);

-- The only way to read a bank account. No role can select the column, so no read escapes the record.
create function operacional.ler_conta_bancaria(p_produtor int, p_usuario text, p_finalidade text)
    returns bytea
    language plpgsql
    security definer
    set search_path = pg_catalog, pg_temp
as $$
begin
    insert into operacional.acesso_dado_pessoal (produtor_id, usuario, finalidade, permitido)
    values (p_produtor, p_usuario, p_finalidade, true);
    return (select conta_bancaria_cifrada from operacional.produtor where id = p_produtor);
end
$$;
revoke all on function operacional.ler_conta_bancaria(int, text, text) from public;
grant execute on function operacional.ler_conta_bancaria(int, text, text) to pagamento;

-- Tells whether there is an account without reading it.
alter table operacional.produtor
    add column conta_informada boolean not null generated always as (conta_bancaria_cifrada is not null) stored;
grant select (conta_informada) on operacional.produtor to pagamento;

grant update (cpf_hash, conta_bancaria_cifrada) on operacional.produtor to pagamento;
grant select, insert on operacional.acesso_dado_pessoal to pagamento;
