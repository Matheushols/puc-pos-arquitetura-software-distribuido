revoke update (cpf_hash, conta_bancaria_cifrada) on operacional.produtor from pagamento;
alter table operacional.produtor drop column conta_informada;
drop function operacional.ler_conta_bancaria(int, text, text);
drop table operacional.acesso_dado_pessoal;
