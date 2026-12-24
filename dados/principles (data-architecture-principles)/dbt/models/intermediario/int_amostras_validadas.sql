-- Validity is calculated here and never written to the source (ADR-D01-03).
with recursive

-- A replacement sample can be invalid too and have its own replacement. The whole chain belongs to the first sample.
cadeia as (
    select codigo_barras, codigo_barras as primeira, 0 as posicao
    from {{ source('operacional', 'amostra') }}
    where contraprova_de is null
    union all
    select a.codigo_barras, c.primeira, c.posicao + 1
    from {{ source('operacional', 'amostra') }} a
    join cadeia c on c.codigo_barras = a.contraprova_de
),

reunidas as (
    select
        a.codigo_barras,
        a.contraprova_de,
        cadeia.primeira,
        cadeia.posicao,
        c.produtor_id,
        c.instante_local as colhida_em,
        c.dia,
        c.mes,
        c.temperatura_c,
        an.analisada_em,
        an.analisada_em - c.dia as dias_ate_analise,
        an.gordura_pct,
        an.proteina_pct,
        an.ccs_mil,
        an.cbt_mil
    from {{ source('operacional', 'amostra') }} a
    join cadeia on cadeia.codigo_barras = a.codigo_barras
    join {{ ref('prep_coletas') }} c on c.coleta_id = a.coleta_id
    left join {{ ref('prep_analises') }} an on an.codigo_barras = a.codigo_barras
),

avaliadas as (
    select
        *,
        case
            when temperatura_c > 7 then                                    -- RN01
                'temperatura do tanque ' || replace(temperatura_c::numeric(4, 1)::text, '.', ',')
                || ' °C na coleta, acima de 7 °C'
            when analisada_em is null then 'sem resultado do laboratório'
            when dias_ate_analise > 7 then                                 -- RN04
                'resultado ' || dias_ate_analise || ' dias depois da coleta, acima de 7'
        end as motivo_invalida
    from reunidas
),

comparadas as (
    select
        *,
        motivo_invalida is null as valida,
        lead(codigo_barras) over cadeia_da_amostra is not null as tem_contraprova,
        min(posicao) filter (where motivo_invalida is null) over (partition by primeira) as primeira_valida,
        first_value(mes) over cadeia_da_amostra as mes_referencia
    from avaliadas
    window cadeia_da_amostra as (partition by primeira order by posicao)
)

select
    codigo_barras,
    produtor_id,
    contraprova_de,
    colhida_em,
    temperatura_c,
    analisada_em,
    gordura_pct,
    proteina_pct,
    ccs_mil,
    cbt_mil,
    valida,
    motivo_invalida,
    case
        when valida then 'VALIDA'
        when tem_contraprova then 'SUBSTITUIDA'
        when analisada_em is null and temperatura_c <= 7 then 'EM_ANALISE'
        else 'INVALIDA'
    end as situacao,
    -- A replacement collected on the 1st still counts for the month of the sample it replaces.
    mes_referencia,
    -- RN05: the replacement only counts when what it replaces is not valid.
    coalesce(posicao = primeira_valida, false) as usada_no_calculo
from comparadas
