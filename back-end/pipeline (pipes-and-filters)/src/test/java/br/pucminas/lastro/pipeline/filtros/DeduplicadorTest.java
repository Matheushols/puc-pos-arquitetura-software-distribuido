package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static br.pucminas.lastro.pipeline.filtros.Lancamentos.comFitid;
import static br.pucminas.lastro.pipeline.filtros.Lancamentos.normalizado;
import static org.assertj.core.api.Assertions.assertThat;

class DeduplicadorTest {

    private static final LocalDate DIA = LocalDate.of(2026, 11, 9);

    @Test
    void descartaFitidJaGravado() { // T09
        Deduplicador deduplicador = new Deduplicador(1, Set.of("FITID:202611120001"));
        SaidaEmMemoria<LancamentoNormalizado> saida = new SaidaEmMemoria<>();

        deduplicador.processar(comFitid(normalizado(1, DIA, "-612.35", "ENERGIA"), "202611120001"), saida);
        deduplicador.processar(comFitid(normalizado(2, DIA, "10.00", "PIX"), "202611140001"), saida);

        assertThat(saida.descartados).isEqualTo(1);
        assertThat(saida.emitidos).extracting(LancamentoNormalizado::chave).containsExactly("FITID:202611140001");
    }

    @Test
    void duasTarifasIdenticasNoMesmoArquivoEntramAsDuas() { // T10
        Deduplicador deduplicador = new Deduplicador(1, Set.of());
        SaidaEmMemoria<LancamentoNormalizado> saida = new SaidaEmMemoria<>();

        deduplicador.processar(normalizado(1, DIA, "-5.00", "TARIFA PIX"), saida);
        deduplicador.processar(normalizado(2, DIA, "-5.00", "TARIFA PIX"), saida);

        assertThat(saida.emitidos).hasSize(2);
        assertThat(saida.emitidos.get(0).chave()).isNotEqualTo(saida.emitidos.get(1).chave()).hasSize(64);
    }

    @Test
    void reimportarOMesmoCsvGeraAsMesmasChavesEDescartaTudo() {
        SaidaEmMemoria<LancamentoNormalizado> primeira = new SaidaEmMemoria<>();
        Deduplicador primeiraImportacao = new Deduplicador(1, Set.of());
        primeiraImportacao.processar(normalizado(1, DIA, "-5.00", "TARIFA PIX"), primeira);
        primeiraImportacao.processar(normalizado(2, DIA, "-5.00", "TARIFA PIX"), primeira);
        Set<String> gravadas = Set.of(primeira.emitidos.get(0).chave(), primeira.emitidos.get(1).chave());

        SaidaEmMemoria<LancamentoNormalizado> segunda = new SaidaEmMemoria<>();
        Deduplicador segundaImportacao = new Deduplicador(1, gravadas);
        segundaImportacao.processar(normalizado(1, DIA, "-5.00", "TARIFA PIX"), segunda);
        segundaImportacao.processar(normalizado(2, DIA, "-5.00", "TARIFA PIX"), segunda);
        segundaImportacao.processar(normalizado(3, DIA, "-5.00", "TARIFA PIX"), segunda);

        assertThat(segunda.descartados).isEqualTo(2);
        assertThat(segunda.emitidos).extracting(LancamentoNormalizado::linha).containsExactly(3);
    }

    @Test
    void aMesmaLinhaEmOutraContaTemOutraChave() {
        SaidaEmMemoria<LancamentoNormalizado> saida = new SaidaEmMemoria<>();

        new Deduplicador(1, Set.of()).processar(normalizado(1, DIA, "-5.00", "TARIFA"), saida);
        new Deduplicador(2, Set.of()).processar(normalizado(1, DIA, "-5.00", "TARIFA"), saida);

        assertThat(saida.emitidos.get(0).chave()).isNotEqualTo(saida.emitidos.get(1).chave());
    }

    @Test
    void fitidRepetidoNoMesmoArquivoEntraUmaVezSo() {
        Deduplicador deduplicador = new Deduplicador(1, Set.of());
        SaidaEmMemoria<LancamentoNormalizado> saida = new SaidaEmMemoria<>();

        deduplicador.processar(comFitid(normalizado(1, DIA, "1.00", "PIX"), "A1"), saida);
        deduplicador.processar(comFitid(normalizado(2, DIA, "1.00", "PIX"), "A1"), saida);

        assertThat(saida.emitidos).hasSize(1);
        assertThat(saida.descartados).isEqualTo(1);
    }
}
