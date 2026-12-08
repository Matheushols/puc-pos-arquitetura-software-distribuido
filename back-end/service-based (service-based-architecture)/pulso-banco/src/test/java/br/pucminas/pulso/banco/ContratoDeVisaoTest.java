package br.pucminas.pulso.banco;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The contract check itself: it must catch a column that disappeared or changed type. */
class ContratoDeVisaoTest {

    private static final Map<String, String> CONTRATO_VW_BLOQUEIO = Map.of(
            "aluno_id", "bigint", "bloqueado", "boolean", "desde", "timestamp with time zone");

    private static BancoPulso banco;

    @BeforeAll
    static void iniciar() {
        banco = BancoPulso.iniciar();
        banco.executarComoAdmin("create schema if not exists ensaio");
    }

    @AfterEach
    void limpar() {
        banco.executarComoAdmin("drop view if exists ensaio.vw_bloqueio");
    }

    @Test
    @DisplayName("Visão que cumpre o contrato, mesmo com coluna a mais, não tem violações")
    void cumpreOContrato() {
        banco.executarComoAdmin("create view ensaio.vw_bloqueio as select 1::bigint as aluno_id, true as bloqueado, "
                + "now() as desde, 'extra'::text as observacao");

        assertThat(ContratoDeVisao.violacoes(banco.admin(), "ensaio", "vw_bloqueio", CONTRATO_VW_BLOQUEIO)).isEmpty();
    }

    @Test
    @DisplayName("T32: a coluna bloqueado removida de vw_bloqueio faz o teste de contrato falhar")
    void t32ColunaRemovida() {
        banco.executarComoAdmin("create view ensaio.vw_bloqueio as select 1::bigint as aluno_id, now() as desde");

        assertThat(ContratoDeVisao.violacoes(banco.admin(), "ensaio", "vw_bloqueio", CONTRATO_VW_BLOQUEIO))
                .containsExactly("ensaio.vw_bloqueio: coluna bloqueado ausente");
    }

    @Test
    @DisplayName("Coluna com tipo trocado também quebra o contrato")
    void tipoTrocado() {
        banco.executarComoAdmin("create view ensaio.vw_bloqueio as select 1::bigint as aluno_id, 'S'::text as bloqueado, "
                + "now() as desde");

        assertThat(ContratoDeVisao.violacoes(banco.admin(), "ensaio", "vw_bloqueio", CONTRATO_VW_BLOQUEIO))
                .containsExactly("ensaio.vw_bloqueio: coluna bloqueado mudou de boolean para text");
    }
}
