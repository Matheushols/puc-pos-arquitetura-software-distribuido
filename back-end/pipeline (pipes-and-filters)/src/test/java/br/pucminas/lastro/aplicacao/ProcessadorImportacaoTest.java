package br.pucminas.lastro.aplicacao;

import br.pucminas.lastro.BancoDeTeste;
import br.pucminas.lastro.dominio.ContaBancaria;
import br.pucminas.lastro.dominio.FormatoExtrato;
import br.pucminas.lastro.dominio.Importacao;
import br.pucminas.lastro.dominio.StatusImportacao;
import br.pucminas.lastro.persistencia.ContaBancariaRepository;
import br.pucminas.lastro.persistencia.ImportacaoRepository;
import br.pucminas.lastro.persistencia.LancamentoRepository;
import br.pucminas.lastro.persistencia.MetricaFiltroRepository;
import br.pucminas.lastro.pipeline.filtros.CabecalhoExtrato;
import br.pucminas.lastro.pipeline.filtros.LeitorExtrato;
import br.pucminas.lastro.pipeline.mensagens.LancamentoBruto;
import br.pucminas.lastro.pipeline.nucleo.Saida;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class ProcessadorImportacaoTest {

    @Autowired
    ProcessadorImportacao processador;
    @Autowired
    ContaBancariaRepository contas;
    @Autowired
    ImportacaoRepository importacoes;
    @Autowired
    LancamentoRepository lancamentos;
    @Autowired
    MetricaFiltroRepository metricas;
    @Autowired
    JdbcTemplate jdbc;

    private Importacao importacao;

    @BeforeEach
    void criarImportacaoRecebida() {
        BancoDeTeste.limpar(jdbc);
        ContaBancaria conta = contas.save(new ContaBancaria("Conta", "999", "0001", "12345-6", null));
        importacao = importacoes.save(new Importacao(conta, "extrato.ofx", "abc", FormatoExtrato.OFX_1, null, null,
                Instant.now()));
    }

    @Test
    void erroInesperadoNaLinha500DeixaAImportacaoFalhouSemNadaGravado() { // T22, RN21
        processador.processar(importacao.getId(), new LeitorQueQuebraNaLinha(500));

        Importacao falhou = importacoes.findById(importacao.getId()).orElseThrow();
        assertThat(falhou.getStatus()).isEqualTo(StatusImportacao.FALHOU);
        assertThat(falhou.getFiltroQueFalhou()).isEqualTo("LeitorQueQuebraNaLinha");
        assertThat(falhou.getConcluidaEm()).isNotNull();
        assertThat(lancamentos.countByImportacaoId(importacao.getId())).isZero();
        assertThat(metricas.findByImportacaoIdOrderByOrdem(importacao.getId())).isEmpty();
    }

    @Test
    void semFalhaESemTitulosGravaTodosOsLancamentosComoPendentes() {
        processador.processar(importacao.getId(), new LeitorQueQuebraNaLinha(Integer.MAX_VALUE));

        Importacao concluida = importacoes.findById(importacao.getId()).orElseThrow();
        assertThat(concluida.getStatus()).isEqualTo(StatusImportacao.CONCLUIDA);
        assertThat(concluida.getResumo().pendentes()).isEqualTo(1_000);
        assertThat(lancamentos.countByImportacaoId(importacao.getId())).isEqualTo(1_000);
    }

    /** Emits valid entries and throws an unexpected exception when it reaches the given line. */
    private record LeitorQueQuebraNaLinha(int linhaQueQuebra) implements LeitorExtrato {

        @Override
        public CabecalhoExtrato cabecalho() {
            return new CabecalhoExtrato(FormatoExtrato.OFX_1, null, null, 1_000, "yyyyMMdd");
        }

        @Override
        public void produzir(Saida<LancamentoBruto> saida) {
            for (int linha = 1; linha <= 1_000; linha++) {
                if (linha == linhaQueQuebra) {
                    throw new IllegalStateException("defeito inesperado");
                }
                saida.emitir(new LancamentoBruto(linha, "20261109", "10.00", "PIX " + linha, "F" + linha, "linha"));
            }
        }
    }
}
