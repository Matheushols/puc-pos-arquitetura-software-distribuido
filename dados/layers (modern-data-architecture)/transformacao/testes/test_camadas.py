"""Cases of section 21 of the README that depend on the rules of the layers."""

import json
from datetime import timedelta

from conftest import hora

MANHA = hora("2027-05-10T07:50:00")


def minutos(n):
    return timedelta(minutes=n)


def test_t01_e_t03_duplicado_fica_no_bronze_e_a_prata_usa_o_horario_do_equipamento(lago):
    evento = lago.evento("estacoes", "marco-zero", "estado", hora("2027-05-10T05:40:00"), hora("2027-05-10T07:40:00"), bicicletas=9, vagas=15)
    lago.receber([evento, evento])
    lago.operacional(MANHA)
    # The same event again, in a later microbatch.
    lago.receber([(evento[0], evento[1], hora("2027-05-10T07:52:00"))])
    lago.operacional(MANHA + minutos(5))
    assert lago.um("SELECT count(*) FROM bronze.eventos_brutos") == 3
    assert lago.sql("SELECT ocorrido_em, recebido_em FROM prata.eventos") == [(hora("2027-05-10T05:40:00"), hora("2027-05-10T07:40:00"))]


def test_t02_estacao_reenvia_3200_eventos(lago):
    inicio = hora("2027-05-10T03:40:00")
    eventos = [
        lago.evento("estacoes", "marco-zero", "estado", inicio + timedelta(seconds=4 * n), hora("2027-05-10T07:40:30"), bicicletas=9, vagas=15)
        for n in range(3200)
    ]
    lago.receber([(t, c, hora("2027-05-10T04:59:00")) for t, c, _ in eventos[:1140]])
    lago.operacional(hora("2027-05-10T05:00:00"))
    assert lago.um("SELECT count(*) FROM prata.eventos") == 1140
    lago.receber(eventos)
    lago.operacional(MANHA)
    assert lago.um("SELECT count(*) FROM bronze.eventos_brutos") == 4340
    assert lago.um("SELECT count(*) FROM prata.eventos") == 3200
    assert lago.um("SELECT count(*) FROM prata.estado_estacoes") == 3200
    sinal = lago.sql("SELECT alvo, situacao, valor FROM plataforma.sinais WHERE sinal = 'duplicados'")
    assert sinal == [("marco-zero", "aviso", 35.6)]


def test_rn03_evento_muito_atrasado_espera_a_noite(lago):
    lago.receber([lago.evento("estacoes", "derby-1", "estado", MANHA, bicicletas=1, vagas=1)])
    lago.operacional(MANHA + minutos(1))
    lago.receber(lago.viagem("tarde", hora("2027-05-09T20:00:00"), 20, recebido=MANHA + minutos(2)))
    lago.operacional(MANHA + minutos(5))
    assert lago.um("SELECT count(*) FROM prata.viagens") == 0
    lago.noturno(hora("2027-05-11T03:00:00"))
    assert lago.sql("SELECT minutos, valor::DOUBLE FROM ouro.cobranca_viagens") == [(20, 8.0)]


def test_eventos_invalidos_nao_entram_na_prata(lago):
    bom = lago.evento("estacoes", "marco-zero", "estado", MANHA, bicicletas=9, vagas=15)
    lago.receber([
        bom,
        ("pedal/estacoes/marco-zero/estado", {"evento_id": "sem-hora", "bicicletas": 1, "vagas": 1}, MANHA),
        ("pedal/estacoes/marco-zero/estado", {"ocorrido_em": MANHA.isoformat(), "bicicletas": 1, "vagas": 1}, MANHA),
        lago.evento("estacoes", "marco-zero", "estado", MANHA + minutos(60), MANHA, bicicletas=1, vagas=1),
        lago.evento("bicicletas", "B0001", "gps", MANHA, viagem_id="v", latitude=100, longitude=0),
        lago.evento("bicicletas", "B0001", "xpto", MANHA),
    ])
    lago.sql(f"INSERT INTO bronze.eventos_brutos VALUES (NULL, 'pedal/estacoes/marco-zero/estado', '\"lixo\"', '{MANHA.isoformat()}', 'teste')")
    lago.operacional(MANHA + minutos(1))
    assert lago.um("SELECT count(*) FROM bronze.eventos_brutos") == 7
    assert lago.sql("SELECT evento_id FROM prata.eventos") == [(bom[1]["evento_id"],)]


def test_t04_e_t05_ponto_no_mar_nao_conta_na_distancia(lago):
    inicio = hora("2027-05-10T07:52:00")
    # 44 points, every 30 seconds, for about 2.7 km to the west, with one of them 2.7 km to the east.
    passo = 2.7 / 43 / 110.2
    pontos = [lago.gps("v1", inicio + timedelta(seconds=30 * n), -8.0631, -34.8711 - passo * n) for n in range(44)]
    pontos[41][1]["longitude"] = pontos[40][1]["longitude"] + 2.7 / 110.1
    lago.receber(lago.viagem("v1", inicio, 22, origem="marco-zero", destino="boa-vista") + pontos)
    lago.operacional(hora("2027-05-10T08:20:00"))
    [(instante, motivo, velocidade)] = lago.sql("SELECT instante, motivo_invalido, velocidade_kmh FROM prata.pontos_gps WHERE NOT valido")
    assert instante == hora("2027-05-10T08:12:30")
    assert motivo == "velocidade implausível"
    assert 320 < velocidade < 328
    [(distancia, fim)] = lago.sql("SELECT distancia_km, tipo_fim FROM prata.viagens")
    assert fim == "FINALIZADA"
    assert 2.65 < distancia < 2.75


def test_t06_viagem_abandonada_termina_no_ultimo_movimento_mais_10_minutos(lago):
    inicio = hora("2027-05-10T06:00:00")
    lago.receber(lago.viagem("v1", inicio, movimento_ate=38))
    lago.operacional(hora("2027-05-10T07:00:00"))
    assert lago.sql("SELECT fim, tipo_fim FROM prata.viagens") == [(None, None)]
    # No new event: the trip becomes abandoned because time passed.
    lago.operacional(hora("2027-05-10T09:40:00"))
    assert lago.sql("SELECT fim, tipo_fim, regra_abandono_versao FROM prata.viagens") == [(inicio + minutos(48), "ABANDONADA", 2)]
    assert lago.sql("SELECT minutos, valor::DOUBLE, regra_versao FROM ouro.cobranca_viagens") == [(48, 8.0, "tarifa-1/abandono-2")]
    # The bicycle appears later in a station: the trip was not abandoned after all.
    lago.receber([lago.evento("estacoes", "derby-2", "devolucao", hora("2027-05-10T09:50:00"), viagem_id="v1", bicicleta_id="B0001")])
    lago.operacional(hora("2027-05-10T09:55:00"))
    assert lago.sql("SELECT tipo_fim, minutos, valor::DOUBLE FROM ouro.cobranca_viagens") == [("FINALIZADA", 230, 32.0)]


def test_rn07_e_rn08_tarifas(lago):
    casos = {"a60": ("avulso", 60, 8), "a61": ("avulso", 61, 16), "s45": ("assinante", 45, 0), "s46": ("assinante", 46, 8), "s106": ("assinante", 106, 16)}
    inicio = hora("2027-05-10T05:00:00")
    lago.receber([e for nome, (plano, duracao, _) in casos.items() for e in lago.viagem(nome, inicio, duracao, plano=plano)])
    lago.operacional(MANHA)
    assert dict(lago.sql("SELECT viagem_id, valor::DOUBLE FROM ouro.cobranca_viagens")) == {n: v for n, (_, _, v) in casos.items()}


def abandonadas(lago):
    """412 abandoned trips in 30 days: 371 end in up to 60 minutes and 41 between 61 and 120, by the new rule."""
    eventos = []
    for n in range(412):
        inicio = hora("2027-04-10T09:00:00") + timedelta(days=n % 30, minutes=n % 60)
        eventos += lago.viagem(f"ab{n}", inicio, movimento_ate=30 if n < 371 else 80, recebido=hora("2027-05-10T06:00:00"))
    return eventos


TOTAL = "SELECT sum(valor)::DOUBLE FROM ouro.cobranca_viagens {} WHERE tipo_fim = 'ABANDONADA' AND dia BETWEEN '2027-04-10' AND '2027-05-09'"


def test_t07_e_t09_reprocessamento_e_viagem_no_tempo(lago):
    fora = lago.viagem("antes", hora("2027-04-09T09:00:00"), movimento_ate=30, recebido=hora("2027-05-10T06:00:00"))
    lago.receber(abandonadas(lago) + fora)
    dez = hora("2027-05-10T10:00:00")
    lago.dbt("build", "--select", "tag:operacional", "tag:mensal", "--vars", '{"regra_abandono": 1}', agora=dez)
    assert lago.um(TOTAL.format("")) == 9888.0
    versao, instante = lago.sql("SELECT snapshot_id, snapshot_time FROM ducklake_snapshots('lago') ORDER BY snapshot_id DESC LIMIT 1")[0]

    janela = '{"desde": "2027-04-10", "ate": "2027-05-09"}'
    lago.dbt("build", "--select", "prata.viagens+", "--full-refresh", "--vars", janela, agora=dez + minutos(5))
    assert lago.um(TOTAL.format("")) == 3624.0
    assert lago.um(TOTAL.format(f"AT (VERSION => {versao})")) == 9888.0
    assert lago.um(TOTAL.format(f"AT (TIMESTAMP => TIMESTAMPTZ '{instante.isoformat()}')")) == 9888.0
    # Outside the window nothing changes, even with --full-refresh.
    assert lago.sql("SELECT regra_abandono_versao, count(*) FROM prata.viagens GROUP BY ALL ORDER BY 1") == [(1, 1), (2, 412)]


def test_rf09_prata_e_ouro_reconstruidos_a_partir_do_bronze(lago):
    lago.receber(abandonadas(lago))
    dez = hora("2027-05-10T10:00:00")
    lago.operacional(dez)
    tabelas = ("prata.eventos", "prata.pontos_gps", "prata.viagens", "ouro.cobranca_viagens")

    def fotografar():
        return {t: lago.sql(f"SELECT * EXCLUDE (atualizado_em) FROM {t} ORDER BY ALL") for t in tabelas}

    antes = fotografar()
    lago.dbt("build", "--select", "prata.eventos+", "--vars", '{"desde": "2027-04-10", "ate": "2027-05-09"}', agora=dez + minutos(5))
    assert fotografar() == antes
    lago.dbt("build", "--select", "prata.eventos+", "--full-refresh", agora=dez + minutos(10))
    assert fotografar() == antes


def semanas(lago, estacao="marco-zero"):
    """Eight Mondays, from 07:30 to 08:00: 149 withdrawals and 62 returns, which give 0.62 and 0.26 per minute."""
    eventos = []
    for total, saindo in ((149, True), (62, False)):
        for n in range(total):
            momento = hora("2027-05-10T07:30:00") - timedelta(weeks=1 + n % 8) + timedelta(seconds=90 * (n // 8))
            inicio = momento if saindo else momento - minutos(10)
            origem, destino = (estacao, "derby-1") if saindo else ("derby-1", estacao)
            eventos += lago.viagem(f"{'s' if saindo else 'c'}{n}", inicio, 40 if saindo else 10, origem, destino, recebido=hora("2027-05-10T06:00:00"))
    return eventos


def test_t10_previsao_da_marco_zero(lago):
    lago.receber(semanas(lago) + [lago.evento("estacoes", "marco-zero", "estado", MANHA, bicicletas=9, vagas=15)])
    lago.operacional(MANHA)
    [(bicicletas, retiradas, devolucoes, saldo, vazia_em, alerta)] = lago.sql(
        "SELECT bicicletas_agora, round(retiradas_por_minuto, 2), round(devolucoes_por_minuto, 2), round(saldo_por_minuto, 2), vazia_em, alerta"
        " FROM ouro.previsao_saldo_estacao WHERE slug = 'marco-zero'")
    assert (bicicletas, float(retiradas), float(devolucoes), float(saldo), alerta) == (9, 0.62, 0.26, -0.36, True)
    assert abs(vazia_em - hora("2027-05-10T08:15:00")) < minutos(0.5)


def test_t11_campo_novo_sem_reescrever_os_arquivos_antigos(lago):
    lago.receber([lago.evento("bicicletas", "B0001", "bateria", MANHA, nivel_pct=80)])
    lago.operacional(MANHA + minutos(1))
    lago.sql("ALTER TABLE prata.eventos DROP COLUMN temperatura_bateria_c")  # the table as it was before April
    arquivos = lago.sql("SELECT data_file FROM ducklake_list_files('lago', 'eventos', schema => 'prata')")
    lago.receber([lago.evento("bicicletas", "B1400", "bateria", MANHA + minutos(2), nivel_pct=80, temperatura_bateria_c=58.5)])
    lago.operacional(MANHA + minutos(5))
    assert lago.sql("SELECT origem_id, temperatura_bateria_c FROM prata.eventos ORDER BY 1") == [("B0001", None), ("B1400", 58.5)]
    assert set(arquivos) < set(lago.sql("SELECT data_file FROM ducklake_list_files('lago', 'eventos', schema => 'prata')"))
    assert lago.sql("SELECT bicicleta_id, motivos FROM ouro.manutencao_bicicletas") == [("B1400", ["bateria quente"])]


def test_t14_teste_falhando_segura_o_ouro(lago):
    lago.receber(lago.viagem("v1", hora("2027-05-10T07:00:00"), 20))
    lago.operacional(MANHA)
    lago.sql("INSERT INTO prata.eventos SELECT * REPLACE (now() AS atualizado_em) FROM prata.eventos LIMIT 1")
    lago.receber(lago.viagem("v2", hora("2027-05-10T07:10:00"), 20))
    # It keeps blocking while nobody fixes it, and not only in the run that finds the problem.
    for n in (5, 10):
        assert "chave_unica_eventos_evento_id" in lago.operacional(MANHA + minutos(n), falha=True)
        assert lago.sql("SELECT viagem_id FROM ouro.cobranca_viagens") == [("v1",)]
    dia = '{"desde": "2027-05-10", "ate": "2027-05-10"}'
    lago.dbt("build", "--select", "prata.eventos+", "--vars", dia, agora=MANHA + minutos(15))
    lago.operacional(MANHA + minutos(20))
    assert lago.sql("SELECT viagem_id FROM ouro.cobranca_viagens ORDER BY 1") == [("v1",), ("v2",)]


def test_regra_do_ouro_quebrada_nao_publica_a_versao(lago):
    lago.receber(lago.viagem("v1", hora("2027-05-10T07:00:00"), 20))
    lago.operacional(MANHA)
    lago.receber(lago.viagem("v2", hora("2027-05-10T07:10:00"), 20))
    saida = lago.operacional(MANHA + minutos(5), "--vars", '{"tarifa_por_hora": -8}', falha=True)
    assert "linhas fora da regra" in saida
    assert lago.sql("SELECT viagem_id, valor::DOUBLE FROM ouro.cobranca_viagens") == [("v1", 8.0)]


def test_t15_compactacao(lago):
    for n in range(12):
        lago.receber([lago.evento("estacoes", "marco-zero", "estado", MANHA + minutos(n), bicicletas=n, vagas=1)])
    lago.operacional(MANHA + minutos(12))
    arquivos = "SELECT count(*) FROM ducklake_list_files('lago', 'eventos_brutos', schema => 'bronze')"
    consulta = "SELECT * FROM bronze.eventos_brutos ORDER BY recebido_em"
    versao = lago.um("SELECT max(snapshot_id) FROM ducklake_snapshots('lago')")
    antes = lago.sql(consulta)
    assert lago.um(arquivos) == 12
    lago.dbt("run-operation", "manutencao_lago", agora=MANHA + minutos(13))
    assert lago.um(arquivos) == 1
    assert lago.sql(consulta) == antes
    assert lago.um(f"SELECT count(*) FROM bronze.eventos_brutos AT (VERSION => {versao - 1})") == 12


def test_rf08_indicadores_so_com_grupos_de_10_viagens(lago):
    dia = hora("2027-04-15T07:00:00")
    eventos = [e for n in range(10) for e in lago.viagem(f"d{n}", dia + minutos(n), 20, movimento_ate=20)]
    eventos += [e for n in range(9) for e in lago.viagem(f"p{n}", dia + minutos(n), 20, origem="pina-1")]
    lago.receber(eventos)
    lago.dbt("build", "--select", "+tag:mensal", agora=hora("2027-05-01T06:00:00"))
    assert lago.sql("SELECT mes, bairro, faixa_horaria, viagens FROM ouro.indicadores_mensais_prefeitura") == [("2027-04", "Derby", "06-09", 10)]
    with open(f"{lago.pasta}/prefeitura-2027-04.csv", encoding="utf-8") as f:
        assert f.read().splitlines()[1].startswith("2027-04,Derby,06-09,10,")


def test_lgpd_exclusao_de_um_usuario(lago):
    lago.receber(lago.viagem("v1", hora("2027-05-10T07:00:00"), 20, movimento_ate=10) + lago.viagem("v2", hora("2027-05-10T07:00:00"), 20, movimento_ate=10))
    lago.operacional(MANHA)
    lago.dbt("run-operation", "excluir_usuario", "--args", json.dumps({"pseudonimo": "u-v1"}), agora=MANHA)
    lago.operacional(MANHA + minutos(5))
    for tabela in ("prata.eventos", "prata.pontos_gps", "prata.viagens"):
        assert lago.sql(f"SELECT DISTINCT viagem_id FROM {tabela}") == [("v2",)], tabela
    assert lago.um("SELECT count(*) FROM bronze.eventos_brutos WHERE payload->>'viagem_id' = 'v1'") == 0
