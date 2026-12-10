package br.pucminas.plateia.unidade.pagamento;

import br.pucminas.plateia.modelo.Entidade;
import br.pucminas.plateia.modelo.EstadoLugar;
import br.pucminas.plateia.modelo.EstadoReserva;
import br.pucminas.plateia.modelo.Ingresso;
import br.pucminas.plateia.modelo.Mudanca;
import br.pucminas.plateia.modelo.Reserva;
import br.pucminas.plateia.unidade.apoio.Cenario;
import br.pucminas.plateia.unidade.apoio.ClusterDeTeste;
import br.pucminas.plateia.unidade.apoio.Cpfs;
import br.pucminas.plateia.unidade.apoio.Unidade;
import br.pucminas.plateia.unidade.erro.ErroNegocio;
import br.pucminas.plateia.unidade.portaria.ResultadoEntrada;
import br.pucminas.plateia.unidade.privacidade.Hmac;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static br.pucminas.plateia.modelo.TipoIngresso.INTEIRA;
import static br.pucminas.plateia.modelo.TipoIngresso.MEIA;
import static br.pucminas.plateia.unidade.apoio.Cenario.item;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PagamentoTest {

    private final Hmac provedor = new Hmac(Unidade.SEGREDO_WEBHOOK);
    private ClusterDeTeste cluster;

    @BeforeAll
    void iniciar() {
        cluster = ClusterDeTeste.iniciar(3);
    }

    @AfterAll
    void parar() {
        cluster.close();
    }

    private RespostaPagamento webhook(int unidade, String idPagamento, String reservaId, String status) {
        String corpo = """
                {"idPagamento":"%s","reservaId":"%s","status":"%s"}""".formatted(idPagamento, reservaId, status);
        return cluster.unidade(unidade).pagamentos.receber(corpo, "sha256=" + provedor.assinarHex(corpo));
    }

    private Reserva reservaDaAna(Cenario cenario) {
        return cluster.unidade(0).reservas.reservarItens("R-" + UUID.randomUUID(), cenario.showId,
                cenario.pedido(cenario.cadeiraInferior,
                        item(cenario.lugarCi("C-12", 18), MEIA, Cpfs.numero(1)),
                        item(cenario.lugarCi("C-12", 17), INTEIRA, Cpfs.numero(2))));
    }

    @Test
    void pagamentoConfirmadoVendeOsLugaresEmiteIngressosEEsperaOKafka() {
        Cenario cenario = Cenario.aberto(cluster);
        Reserva reserva = reservaDaAna(cenario);
        RespostaPagamento inicio = cluster.unidade(1).pagamentos.iniciar(reserva.reservaId());
        assertThat(inicio.valor()).isEqualByComparingTo("858.00");

        RespostaPagamento resposta = webhook(2, inicio.idPagamento(), reserva.reservaId(), "CONFIRMADO");

        assertThat(resposta.resultado()).isEqualTo(RespostaPagamento.Resultado.VENDIDA);
        assertThat(resposta.ingressos()).hasSize(2);
        Unidade unidade = cluster.unidade(0);
        assertThat(unidade.grade.reservas().get(reserva.reservaId()).estado()).isEqualTo(EstadoReserva.PAGA);
        assertThat(unidade.grade.lugares().get(cenario.lugarCi("C-12", 18)).estado()).isEqualTo(EstadoLugar.VENDIDO);
        assertThat(unidade.grade.contadores().get(cenario.cadeiraInferior).vendidos()).isEqualTo(2);
        List<Mudanca> sincronas = cluster.bomba.sincronas().stream()
                .filter(m -> m.estado().toString().contains(reserva.reservaId())).toList();
        assertThat(sincronas).extracting(Mudanca::entidade)
                .contains(Entidade.RESERVA, Entidade.LUGAR, Entidade.INGRESSO);
    }

    @Test
    void t09_mesmoWebhookDuasVezesFazUmaVenda() {
        Cenario cenario = Cenario.aberto(cluster);
        Reserva reserva = reservaDaAna(cenario);
        String idPagamento = cluster.unidade(0).pagamentos.iniciar(reserva.reservaId()).idPagamento();

        RespostaPagamento primeira = webhook(0, idPagamento, reserva.reservaId(), "CONFIRMADO");
        RespostaPagamento segunda = webhook(1, idPagamento, reserva.reservaId(), "CONFIRMADO");

        assertThat(segunda.resultado()).isEqualTo(RespostaPagamento.Resultado.VENDIDA);
        assertThat(segunda.ingressos()).isEqualTo(primeira.ingressos());
        assertThat(cluster.unidade(2).grade.contadores().get(cenario.cadeiraInferior).vendidos()).isEqualTo(2);
        assertThat(cluster.unidade(2).grade.ingressos().values().stream()
                .filter(i -> i.reservaId().equals(reserva.reservaId()))).hasSize(2);
    }

    @Test
    void t08_pagamentoConfirmadoUmSegundoDepoisDeExpirar() {
        Cenario cenario = Cenario.aberto(cluster);
        Reserva reserva = reservaDaAna(cenario);
        String idPagamento = cluster.unidade(0).pagamentos.iniciar(reserva.reservaId()).idPagamento();
        cluster.relogio.avancar(Duration.ofMinutes(10).plusSeconds(1));

        RespostaPagamento resposta = webhook(1, idPagamento, reserva.reservaId(), "CONFIRMADO");

        assertThat(resposta.resultado()).isEqualTo(RespostaPagamento.Resultado.ESTORNADA);
        Unidade unidade = cluster.unidade(2);
        assertThat(unidade.grade.reservas().get(reserva.reservaId()).estado()).isEqualTo(EstadoReserva.ESTORNADA);
        assertThat(unidade.grade.lugares().get(cenario.lugarCi("C-12", 18)).estado()).isEqualTo(EstadoLugar.DISPONIVEL);
        assertThat(unidade.grade.contadores().get(cenario.cadeiraInferior).vendidos()).isZero();
    }

    @Test
    void pistaGanhaLugaresNumeradosEmSequenciaNaVenda() {
        Cenario cenario = Cenario.aberto(cluster);
        Reserva reserva = cluster.unidade(0).reservas.reservarItens("R-" + UUID.randomUUID(), cenario.showId,
                cenario.pedido(cenario.pista, item(null, INTEIRA, Cpfs.numero(5)), item(null, MEIA, Cpfs.numero(6))));
        String idPagamento = cluster.unidade(0).pagamentos.iniciar(reserva.reservaId()).idPagamento();

        webhook(1, idPagamento, reserva.reservaId(), "CONFIRMADO");

        Reserva vendida = cluster.unidade(2).grade.reservas().get(reserva.reservaId());
        assertThat(vendida.lugares()).containsExactly(cenario.pista + "-000001", cenario.pista + "-000002");
        assertThat(cluster.unidade(2).grade.lugares().get(cenario.pista + "-000002").estado())
                .isEqualTo(EstadoLugar.VENDIDO);
    }

    @Test
    void kafkaForaNaVendaResponde503EOReenvioDoProvedorConclui() {
        Cenario cenario = Cenario.aberto(cluster);
        Reserva reserva = reservaDaAna(cenario);
        String idPagamento = cluster.unidade(0).pagamentos.iniciar(reserva.reservaId()).idPagamento();

        cluster.bomba.simularKafkaFora(true);
        try {
            assertThatThrownBy(() -> webhook(0, idPagamento, reserva.reservaId(), "CONFIRMADO"))
                    .isInstanceOfSatisfying(ErroNegocio.class, erro -> assertThat(erro.status().value()).isEqualTo(503));
        } finally {
            cluster.bomba.simularKafkaFora(false);
        }
        RespostaPagamento reenvio = webhook(1, idPagamento, reserva.reservaId(), "CONFIRMADO");

        assertThat(reenvio.resultado()).isEqualTo(RespostaPagamento.Resultado.VENDIDA);
        assertThat(cluster.bomba.sincronas()).anyMatch(m -> m.entidade() == Entidade.RESERVA
                && m.id().equals(reserva.reservaId()) && m.estado().get("estado").asText().equals("PAGA"));
    }

    @Test
    void webhookSemAssinaturaValidaEPagamentoDesconhecidoSaoRecusados() {
        Cenario cenario = Cenario.aberto(cluster);
        Reserva reserva = reservaDaAna(cenario);
        String corpo = """
                {"idPagamento":"PAG-X","reservaId":"%s","status":"CONFIRMADO"}""".formatted(reserva.reservaId());

        assertThatThrownBy(() -> cluster.unidade(0).pagamentos.receber(corpo, "sha256=00"))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> assertThat(erro.status().value()).isEqualTo(401));
        assertThatThrownBy(() -> webhook(0, "PAG-INVENTADO", reserva.reservaId(), "CONFIRMADO"))
                .isInstanceOfSatisfying(ErroNegocio.class, erro -> assertThat(erro.status().value()).isEqualTo(422));
    }

    @Test
    void t21_qrUsadoDuasVezesNaPortaria() {
        Cenario cenario = Cenario.aberto(cluster);
        Reserva reserva = reservaDaAna(cenario);
        String idPagamento = cluster.unidade(0).pagamentos.iniciar(reserva.reservaId()).idPagamento();
        webhook(0, idPagamento, reserva.reservaId(), "CONFIRMADO");
        Ingresso meia = cluster.unidade(1).pagamentos.ingressos(reserva.reservaId()).stream()
                .filter(i -> i.tipo() == MEIA).findFirst().orElseThrow();

        ResultadoEntrada primeira = cluster.unidade(2).portaria.validar(meia.qrAssinado());
        ResultadoEntrada segunda = cluster.unidade(0).portaria.validar(meia.qrAssinado());

        assertThat(primeira.liberar()).isTrue();
        assertThat(primeira.conferirDocumentoMeia()).isTrue();
        assertThat(primeira.cpf()).isEqualTo("***.000.001-**");
        assertThat(segunda.liberar()).isFalse();
        assertThat(segunda.motivo()).isEqualTo(ResultadoEntrada.Motivo.JA_UTILIZADO);
    }

    @Test
    void qrInventadoOuAlteradoERecusado() {
        Unidade unidade = cluster.unidade(0);
        String falso = unidade.assinador.assinar("I-FALSO", "CI-C-1-1", "show", "hash");
        String alterado = falso.substring(0, falso.length() - 2) + "xx";

        assertThat(unidade.portaria.validar("qualquer coisa").motivo()).isEqualTo(ResultadoEntrada.Motivo.QR_INVALIDO);
        assertThat(unidade.portaria.validar(alterado).motivo()).isEqualTo(ResultadoEntrada.Motivo.QR_INVALIDO);
        assertThat(unidade.portaria.validar(falso).motivo())
                .isEqualTo(ResultadoEntrada.Motivo.INGRESSO_NAO_ENCONTRADO);
    }
}
