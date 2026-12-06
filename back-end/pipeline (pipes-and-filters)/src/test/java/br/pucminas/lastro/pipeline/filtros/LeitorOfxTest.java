package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.FormatoExtrato;
import br.pucminas.lastro.pipeline.mensagens.LancamentoBruto;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static br.pucminas.lastro.pipeline.filtros.Extratos.CONTA_SECAO_14;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LeitorOfxTest {

    @Test
    void leOCabecalhoEOsOitoLancamentosDoExtratoDaSecao14() {
        LeitorOfx leitor = new LeitorOfx(Extratos.ler(Extratos.SECAO_14), CONTA_SECAO_14, 20_000);
        SaidaEmMemoria<LancamentoBruto> saida = new SaidaEmMemoria<>();

        leitor.produzir(saida);

        assertThat(leitor.cabecalho()).isEqualTo(new CabecalhoExtrato(FormatoExtrato.OFX_1,
                LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 13), 8, "yyyyMMdd"));
        assertThat(saida.emitidos).hasSize(8);
        assertThat(saida.emitidos.getFirst()).satisfies(primeiro -> {
            assertThat(primeiro.linha()).isEqualTo(1);
            assertThat(primeiro.data()).isEqualTo("20261109100512[-3:BRT]");
            assertThat(primeiro.valor()).isEqualTo("1250.00");
            assertThat(primeiro.historico()).isEqualTo("PIX RECEBIDO CAFE DO PONTO");
            assertThat(primeiro.fitid()).isEqualTo("202611090001");
            assertThat(primeiro.conteudoOriginal()).contains("FITID=202611090001");
        });
    }

    @Test
    void respeitaOCharset1252DoCabecalho() { // T05
        LeitorOfx leitor = new LeitorOfx(Extratos.ler(Extratos.SECAO_14), CONTA_SECAO_14, 20_000);
        SaidaEmMemoria<LancamentoBruto> saida = new SaidaEmMemoria<>();

        leitor.produzir(saida);

        assertThat(saida.emitidos).extracting(LancamentoBruto::historico)
                .contains("PIX RECEBIDO PADARIA BOM GRÃO", "TARIFA PACOTE SERVIÇOS");
    }

    @Test
    void leOfx2EmXmlUsandoNameQuandoNaoHaMemo() {
        LeitorOfx leitor = new LeitorOfx(Extratos.ler("ofx2-utf8.ofx"), CONTA_SECAO_14, 20_000);
        SaidaEmMemoria<LancamentoBruto> saida = new SaidaEmMemoria<>();

        leitor.produzir(saida);

        assertThat(leitor.cabecalho().formato()).isEqualTo(FormatoExtrato.OFX_2);
        assertThat(leitor.cabecalho().inicio()).isEqualTo(LocalDate.of(2026, 11, 9));
        assertThat(saida.emitidos).extracting(LancamentoBruto::historico)
                .containsExactly("PIX RECEBIDO CAFE DO PONTO", "PADARIA BOM GRÃO");
    }

    @Test
    void recusaOfxDeOutraConta() { // T20
        byte[] extrato = Extratos.ler(Extratos.SECAO_14);
        IdentificacaoConta outraConta = new IdentificacaoConta("999", "54321-0");

        assertThatThrownBy(() -> new LeitorOfx(extrato, outraConta, 20_000))
                .isInstanceOf(ExtratoDeOutraContaException.class);
        assertThatThrownBy(() -> new LeitorOfx(extrato, new IdentificacaoConta("001", "12345-6"), 20_000))
                .isInstanceOf(ExtratoDeOutraContaException.class);
    }

    @Test
    void aceitaAMesmaContaEscritaComZerosEPontuacaoDiferentes() {
        IdentificacaoConta mesmaConta = new IdentificacaoConta("0999", "0012345.6");

        assertThat(new LeitorOfx(Extratos.ler(Extratos.SECAO_14), mesmaConta, 20_000).cabecalho().quantidadeLancamentos())
                .isEqualTo(8);
    }

    @Test
    void recusaXmlComDoctypeSemLerNadaDoServidor() { // T21
        byte[] malicioso = Extratos.ler("ofx2-xxe.ofx");

        assertThatThrownBy(() -> new LeitorOfx(malicioso, CONTA_SECAO_14, 20_000))
                .isInstanceOf(ExtratoInvalidoException.class)
                .hasMessageNotContaining("root:");
    }

    @Test
    void recusaExtratoComMaisLancamentosQueOLimite() {
        assertThatThrownBy(() -> new LeitorOfx(Extratos.ler(Extratos.SECAO_14), CONTA_SECAO_14, 7))
                .isInstanceOf(ExtratoGrandeDemaisException.class)
                .hasMessageContaining("8");
    }

    @Test
    void recusaArquivoQueNaoEOfx() {
        byte[] csv = "data;valor;historico\n09/11/2026;10,00;PIX".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> new LeitorOfx(csv, CONTA_SECAO_14, 20_000))
                .isInstanceOf(ExtratoInvalidoException.class);
    }

    @Test
    void recusaOfx1SemOElementoOfx() {
        byte[] quebrado = "OFXHEADER:100\nCHARSET:1252\n\n<HTML>".getBytes(StandardCharsets.ISO_8859_1);

        assertThatThrownBy(() -> new LeitorOfx(quebrado, CONTA_SECAO_14, 20_000))
                .isInstanceOf(ExtratoInvalidoException.class);
    }
}
