package br.pucminas.martelo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;

import br.pucminas.martelo.aplicacao.EventoPublicado;
import br.pucminas.martelo.dominio.EventoLote;
import br.pucminas.martelo.dominio.TipoEvento;
import br.pucminas.martelo.tempo_real.protocolo.EscritorMensagens;
import br.pucminas.martelo.tempo_real.sessoes.RegistroSessoes;
import br.pucminas.martelo.tempo_real.sessoes.SessaoCliente;
import br.pucminas.martelo.teste.ClienteDeTeste;
import br.pucminas.martelo.teste.InstanciaDeTeste;
import br.pucminas.martelo.teste.Pregao;

/** Section 10: whoever drops comes back through any instance and misses nothing. */
class ReconexaoIT {

    private final InstanciaDeTeste um = InstanciaDeTeste.permanente(1);
    private final InstanciaDeTeste dois = InstanciaDeTeste.permanente(2);

    @Test
    void t11_recebeSoOQuePerdeuEOEstado() {
        Pregao pregao = new Pregao(um).abrir();
        pregao.registrarSemPublicar(2, 9);

        try (ClienteDeTeste cliente = reconectar(pregao, dois, 6)) {
            JsonNode estado = cliente.proxima("ESTADO_LOTE");

            assertThat(cliente.sequencias()).containsExactly(7L, 8L, 9L);
            assertThat(cliente.recebidas("LANCE_ACEITO"))
                    .allSatisfy(evento -> assertThat(evento.at("/dados/recuperado").asBoolean()).isTrue());
            assertThat(estado.path("seq").asLong()).isEqualTo(9);
            assertThat(estado.at("/dados/status").asText()).isEqualTo("ABERTO");
        }
    }

    @Test
    void t12_atrasoGrandeDemaisSoRecebeOEstado() {
        Pregao pregao = new Pregao(um).abrir();
        pregao.registrarSemPublicar(2, 601);

        try (ClienteDeTeste cliente = reconectar(pregao, dois, 1)) {
            assertThat(cliente.proxima("ESTADO_LOTE").path("seq").asLong()).isEqualTo(601);
            assertThat(cliente.sequencias()).isEmpty();
        }
        try (ClienteDeTeste noLimite = reconectar(pregao, dois, 101)) {
            noLimite.proxima("ESTADO_LOTE");
            assertThat(noLimite.sequencias()).hasSize(500);
        }
    }

    @Test
    void limiteDaRecuperacaoSomaTodosOsLotesComPrioridadeParaOQueEstaEmPregao() {
        Pregao pregao = new Pregao(um).comLote(13).comLote(15).abrir();
        pregao.registrarSemPublicar(2, 401);

        try (ClienteDeTeste cliente = ClienteDeTeste.conectar(dois, UUID.randomUUID(), "comprador")
                .entrar(pregao.leilao, Map.of(13, 1L, Pregao.LOTE, 1L, 15, 301L))) {
            for (int i = 0; i < 3; i++) {
                assertThat(cliente.proxima("ESTADO_LOTE").path("seq").asLong()).isEqualTo(401);
            }

            assertThat(cliente.recebidas("LANCE_ACEITO").stream()
                    .collect(Collectors.groupingBy(evento -> evento.path("lote").asInt(), Collectors.counting())))
                    .isEqualTo(Map.of(Pregao.LOTE, 400L, 15, 100L));
        }
    }

    @Test
    void buracoEhPreenchidoNaMesmaConexaoESegueAoVivo() {
        Pregao pregao = new Pregao(um).abrir();
        UUID beatriz = pregao.comprador("Beatriz");
        try (ClienteDeTeste cliente = pregao.conectar(um, beatriz)) {
            cliente.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "b-1");
            cliente.comSeq(2);

            cliente.entrar(pregao.leilao, Map.of(Pregao.LOTE, 1L));

            assertThat(cliente.comSeq(2).at("/dados/recuperado").asBoolean()).isTrue();
            cliente.proxima("ESTADO_LOTE");
            try (ClienteDeTeste carlos = pregao.conectar(dois, pregao.comprador("Carlos"))) {
                carlos.lancar(pregao.leilao, Pregao.LOTE, "2850.00", "c-1");
                assertThat(cliente.comSeq(3).at("/dados").has("recuperado")).isFalse();
            }
        }
    }

    @Test
    void eventoAtrasadoDoLeilaoAnteriorNaoEntraNoNovo() {
        Pregao anterior = new Pregao(um).abrir();
        Pregao novo = new Pregao(um).abrir();
        UUID beatriz = novo.comprador("Beatriz");
        try (ClienteDeTeste cliente = anterior.conectar(um, beatriz)) {
            SessaoCliente sessao = um.bean(RegistroSessoes.class).doLeilao(anterior.leilao).iterator().next();
            cliente.entrar(novo.leilao);
            cliente.proxima("ESTADO_LOTE");
            EventoLote atrasado = new EventoLote(9, TipoEvento.LANCE_ACEITO, Instant.now(), Map.of(), null);

            sessao.entregar(um.bean(EscritorMensagens.class)
                    .aviso(new EventoPublicado(anterior.leilao, Pregao.LOTE, atrasado), false));
            cliente.lancar(novo.leilao, Pregao.LOTE, "2800.00", "b-1");

            assertThat(cliente.comSeq(2).path("leilao").asText()).isEqualTo(novo.leilao);
            assertThat(cliente.sequencias()).containsExactly(2L);
        }
    }

    @Test
    void t16_instanciaSaiEOsClientesContinuamNaOutra() {
        Pregao pregao = new Pregao(um).abrir();
        InstanciaDeTeste queSai = InstanciaDeTeste.subir("martelo-que-sai");
        UUID beatriz = pregao.comprador("Beatriz");
        ClienteDeTeste antes = pregao.conectar(queSai, beatriz);
        antes.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "b-1");
        antes.comSeq(2);

        queSai.close();
        assertThat(antes.fechamento()).isEqualTo(1001);
        try (ClienteDeTeste carlos = pregao.conectar(um, pregao.comprador("Carlos"))) {
            carlos.lancar(pregao.leilao, Pregao.LOTE, "2850.00", "c-1");
            carlos.comSeq(3);
        }

        try (ClienteDeTeste depois = ClienteDeTeste.conectar(dois, beatriz, "comprador")
                .entrar(pregao.leilao, Map.of(Pregao.LOTE, 2L))) {
            assertThat(depois.comSeq(3).at("/dados/valor").asText()).isEqualTo("2850.00");
            depois.lancar(pregao.leilao, Pregao.LOTE, "2900.00", "b-2");
            depois.comSeq(4);
            assertThat(depois.sequencias()).isEqualTo(List.of(3L, 4L));
        }
    }

    private static ClienteDeTeste reconectar(Pregao pregao, InstanciaDeTeste onde, long ultima) {
        return ClienteDeTeste.conectar(onde, UUID.randomUUID(), "comprador")
                .entrar(pregao.leilao, Map.of(Pregao.LOTE, ultima));
    }
}
