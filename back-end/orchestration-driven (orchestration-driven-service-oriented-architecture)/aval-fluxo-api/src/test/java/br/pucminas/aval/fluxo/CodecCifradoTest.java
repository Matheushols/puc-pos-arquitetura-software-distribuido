package br.pucminas.aval.fluxo;

import br.pucminas.aval.api.clientes.DadosCliente;
import io.temporal.api.common.v1.Payloads;
import io.temporal.common.converter.DataConverter;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CodecCifradoTest {

    @Test
    void oHistoricoNaoMostraOCpfNemAChave() {
        DataConverter conversor = CodecCifrado.conversor("segredo-temporal-de-teste");
        var pedido = new PedidoConcessao(UUID.randomUUID(),
                new DadosCliente("12345670240", "Lucas Andrade", LocalDate.of(1992, 3, 10), "l@x.com", "31"),
                new BigDecimal("10000.00"), 12, new BigDecimal("4200.00"), "lucas@ok");

        Payloads gravado = conversor.toPayloads(pedido).orElseThrow();
        String bruto = gravado.toByteString().toString(StandardCharsets.ISO_8859_1);
        assertThat(bruto).doesNotContain("12345670240").doesNotContain("lucas@ok").contains(CodecCifrado.ENCODING);

        PedidoConcessao lido = conversor.fromPayloads(0, Optional.of(gravado), PedidoConcessao.class, PedidoConcessao.class);
        assertThat(lido).isEqualTo(pedido);
    }

    @Test
    void idDoFluxoNaoTemOCpf() {
        assertThat(Concessao.idDoFluxo("a".repeat(64))).isEqualTo("concessao-" + "a".repeat(32));
    }
}
