package br.pucminas.trilha.plataforma;

import br.pucminas.trilha.plataforma.consumo.RegistroEmMemoria;
import br.pucminas.trilha.plataforma.eventos.Envelope;
import br.pucminas.trilha.plataforma.eventos.Evento;
import br.pucminas.trilha.plataforma.eventos.EventoIlegivelException;
import br.pucminas.trilha.plataforma.eventos.JsonEventos;
import br.pucminas.trilha.plataforma.rastreamento.Rastreamento;
import io.opentelemetry.api.trace.Span;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlataformaTest {

    record VendaDeTeste(String alunoId, BigDecimal valor) implements Evento {
        @Override
        public String topico() {
            return "assinaturas";
        }

        @Override
        public String chave() {
            return alunoId;
        }
    }

    record VendaSemValor(String alunoId) {
    }

    record VendaComPrimitivo(String alunoId, int parcelas) {
    }

    @Test
    void envelopeIdaEVoltaMantemOTipoEAEscalaDoDinheiro() {
        Envelope envelope = Envelope.de(new VendaDeTeste("aluno-1", new BigDecimal("197.00")), UUID.randomUUID(),
                null, Instant.parse("2026-12-03T18:20:00Z"));

        String json = JsonEventos.escrever(envelope);
        Envelope lido = JsonEventos.ler(json);

        assertThat(json).contains("\"valor\":197.00");
        assertThat(JsonEventos.tipoDe(json)).isEqualTo("VendaDeTeste");
        assertThat(lido.dadosComo(VendaDeTeste.class).valor()).isEqualByComparingTo("197.00");
        assertThat(lido.dadosComo(VendaSemValor.class).alunoId()).isEqualTo("aluno-1");
    }

    @Test
    void campoPrimitivoAusenteEhEventoIlegivel() {
        Envelope envelope = Envelope.de(new VendaDeTeste("aluno-1", BigDecimal.ONE), UUID.randomUUID(), null,
                Instant.now());

        assertThatThrownBy(() -> envelope.dadosComo(VendaComPrimitivo.class))
                .isInstanceOf(EventoIlegivelException.class);
        assertThatThrownBy(() -> JsonEventos.ler("[1,2]")).isInstanceOf(EventoIlegivelException.class);
        assertThatThrownBy(() -> JsonEventos.ler("{\"tipo\":\"X\"}")).isInstanceOf(EventoIlegivelException.class);
    }

    @Test
    void traceparentDoEnvelopeViraOContextoDoEnvio() {
        String traceparent = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";

        Span span = Span.fromContext(Rastreamento.contextoDe(traceparent));

        assertThat(span.getSpanContext().getTraceId()).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
        assertThat(span.getSpanContext().getSpanId()).isEqualTo("00f067aa0ba902b7");
        assertThat(Rastreamento.traceparentAtual()).isNull();
    }

    @Test
    void registroEmMemoriaAplicaUmaVezEEsqueceQuandoOEfeitoFalha() {
        RegistroEmMemoria registro = new RegistroEmMemoria();
        UUID evento = UUID.randomUUID();
        AtomicInteger aplicacoes = new AtomicInteger();

        assertThatThrownBy(() -> registro.executarUmaVez("busca", evento, () -> {
            throw new IllegalStateException("OpenSearch fora");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(registro.executarUmaVez("busca", evento, aplicacoes::incrementAndGet)).isTrue();
        assertThat(registro.executarUmaVez("busca", evento, aplicacoes::incrementAndGet)).isFalse();
        assertThat(aplicacoes).hasValue(1);
    }
}
