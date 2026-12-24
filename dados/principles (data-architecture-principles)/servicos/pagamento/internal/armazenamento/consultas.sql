-- name: UltimaTransformacao :one
select coalesce(sucesso, false)::boolean as sucesso, terminada_em
from qualidade.transformacao order by iniciada_em desc limit 1;

-- name: UltimaExecucao :one
select id, iniciada_em from qualidade.execucao where mes = $1 order by id desc limit 1;

-- name: Resultados :many
select regra, dimensao, tabela, dono, critica, escopo, situacao
from qualidade.resultado where execucao_id = $1 order by dimensao, regra;

-- name: ProdutoresReprovados :many
select produtor_id, regra from qualidade.produtor_reprovado where execucao_id = $1 order by produtor_id, regra;

-- name: TabelaVigente :one
select versao, regras from operacional.tabela_preco
where vigente_desde <= @dia::date order by vigente_desde desc limit 1;

-- name: Insumos :many
select v.produtor_id, v.litros, q.gordura_media, q.proteina_media, q.ccs_geometrica, q.cbt_geometrica
from analitico.fct_volume_mensal v
left join analitico.fct_qualidade_mensal q on q.produtor_id = v.produtor_id and q.mes = v.mes
where v.mes = $1
order by v.produtor_id;

-- name: AmostrasUsadas :many
select produtor_id, codigo_barras from analitico.int_amostras_validadas
where mes_referencia = $1 and usada_no_calculo
order by produtor_id, codigo_barras;

-- name: UltimosPagamentos :many
select distinct on (produtor_id) * from operacional.pagamento
where mes = $1 order by produtor_id, versao_calculo desc;

-- name: VersoesDoPagamento :many
select * from operacional.pagamento where produtor_id = $1 and mes = $2 order by versao_calculo desc;

-- name: Componentes :many
select componente, valor_medido, faixa, valor_por_litro from operacional.pagamento_componente
where produtor_id = $1 and mes = $2 and versao_calculo = $3
order by array_position(array['BASE', 'GORDURA', 'PROTEINA', 'CCS', 'CBT'], componente::text);

-- name: AnalisesDosPagamentos :many
select produtor_id, versao_calculo, codigo_barras from operacional.pagamento_analise
where mes = $1 order by produtor_id, versao_calculo, codigo_barras;

-- name: AnalisesUsadas :many
select codigo_barras from operacional.pagamento_analise
where produtor_id = $1 and mes = $2 and versao_calculo = $3 order by codigo_barras;

-- name: InserirPagamentos :copyfrom
insert into operacional.pagamento (produtor_id, mes, versao_calculo, origem, litros, preco_litro, valor_bruto,
    valor_a_pagar, tabela_versao, status, motivo_bloqueio, calculado_em)
values ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12);

-- name: InserirComponentes :copyfrom
insert into operacional.pagamento_componente
    (produtor_id, mes, versao_calculo, componente, valor_medido, faixa, valor_por_litro)
values ($1, $2, $3, $4, $5, $6, $7);

-- name: InserirAnalisesUsadas :copyfrom
insert into operacional.pagamento_analise (produtor_id, mes, versao_calculo, codigo_barras) values ($1, $2, $3, $4);

-- name: InserirFechamento :exec
insert into operacional.fechamento (mes, executado_em, executado_por) values ($1, $2, $3);

-- name: AprovarPagamentos :execrows
update operacional.pagamento p set status = 'APROVADO'
where p.mes = $1 and p.status = 'CALCULADO' and p.versao_calculo = (
    select max(u.versao_calculo) from operacional.pagamento u where u.produtor_id = p.produtor_id and u.mes = p.mes);

-- name: MudarStatus :execrows
update operacional.pagamento set status = @para
where produtor_id = @produtor_id and mes = @mes and versao_calculo = @versao_calculo and status = @de;

-- name: ProdutoresSemConta :many
select distinct p.produtor_id
from operacional.pagamento p join operacional.produtor r on r.id = p.produtor_id
where ((p.mes = @mes and p.status = 'APROVADO') or (p.mes < @mes and p.status = 'RECALCULADO')) and not r.conta_informada
order by p.produtor_id;

-- name: InserirEnvio :one
insert into operacional.envio_erp (mes, criado_em, criado_por) values ($1, $2, $3) returning id;

-- name: EnviarPagamentos :many
update operacional.pagamento p set status = 'ENVIADO', envio_id = @envio_id
where (p.mes = @mes and p.status = 'APROVADO') or (p.mes < @mes and p.status = 'RECALCULADO')
returning p.valor_a_pagar;

-- name: PagamentosDoEnvio :many
select produtor_id, mes, versao_calculo, valor_bruto, valor_a_pagar from operacional.pagamento
where envio_id = $1 order by produtor_id, mes;

-- name: Produtor :one
select id, nome from operacional.produtor where id = $1;

-- name: AnalisesParaPlanilha :many
select an.codigo_barras, f.produtor_id, an.gordura_pct, an.proteina_pct, an.ccs_mil, an.cbt_mil
from operacional.analise an
join analitico.int_amostras_validadas f on f.codigo_barras = an.codigo_barras
where an.codigo_barras = any(@codigos::text[]) order by an.codigo_barras;

-- name: AmostrasDoMes :many
select codigo_barras, contraprova_de, colhida_em, temperatura_c, analisada_em, gordura_pct, proteina_pct, ccs_mil,
    cbt_mil, situacao, motivo_invalida, usada_no_calculo
from analitico.int_amostras_validadas
where produtor_id = $1 and mes_referencia = $2 order by colhida_em;

-- name: InserirContestacao :exec
insert into operacional.contestacao
    (id, produtor_id, mes, versao_contestada, motivo, status, aberta_em, responder_ate)
values ($1, $2, $3, $4, $5, 'ABERTA', $6, $7);

-- name: Contestacao :one
select * from operacional.contestacao where id = $1;

-- name: Contestacoes :many
select * from operacional.contestacao
where (sqlc.narg(status)::text is null or status = sqlc.narg(status)) order by aberta_em limit 200;

-- name: AssumirContestacao :execrows
update operacional.contestacao set status = 'EM_ANALISE' where id = $1 and status = 'ABERTA';

-- name: ResponderContestacao :execrows
update operacional.contestacao
set status = 'RESPONDIDA', resultado = $2, resposta = $3, versao_calculo_resultante = $4, respondida_em = $5
where id = $1 and status = 'EM_ANALISE';

-- name: Acesso :one
select * from operacional.acesso where login = $1;

-- name: InserirAcesso :execrows
insert into operacional.acesso (login, senha_hash, papel, produtor_id) values ($1, $2, $3, $4)
on conflict (login) do nothing;

-- name: GravarDadosPessoais :execrows
update operacional.produtor set cpf_hash = $2, conta_bancaria_cifrada = $3 where id = $1;

-- name: LerContaBancaria :one
select operacional.ler_conta_bancaria(@produtor_id, @usuario, @finalidade) as conta;

-- name: RegistrarAcessoNegado :exec
insert into operacional.acesso_dado_pessoal (produtor_id, usuario, finalidade, permitido) values ($1, $2, $3, false);

-- name: FechamentosSemLinhagem :one
select exists (select from operacional.fechamento where linhagem_registrada_em is null);

-- name: MarcarLinhagem :exec
update operacional.fechamento set linhagem_registrada_em = $1 where linhagem_registrada_em is null;
