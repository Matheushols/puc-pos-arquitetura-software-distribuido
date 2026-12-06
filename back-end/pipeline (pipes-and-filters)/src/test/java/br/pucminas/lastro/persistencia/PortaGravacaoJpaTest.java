package br.pucminas.lastro.persistencia;

import br.pucminas.lastro.BancoDeTeste;
import br.pucminas.lastro.dominio.ContaBancaria;
import br.pucminas.lastro.dominio.Contato;
import br.pucminas.lastro.dominio.FormatoExtrato;
import br.pucminas.lastro.dominio.Importacao;
import br.pucminas.lastro.dominio.Lancamento;
import br.pucminas.lastro.dominio.OrigemConciliacao;
import br.pucminas.lastro.dominio.StatusImportacao;
import br.pucminas.lastro.dominio.StatusLancamento;
import br.pucminas.lastro.dominio.StatusTitulo;
import br.pucminas.lastro.dominio.TipoContato;
import br.pucminas.lastro.dominio.TipoTitulo;
import br.pucminas.lastro.dominio.Titulo;
import br.pucminas.lastro.pipeline.filtros.LoteImportacao;
import br.pucminas.lastro.pipeline.mensagens.Candidato;
import br.pucminas.lastro.pipeline.mensagens.LancamentoCategorizado;
import br.pucminas.lastro.pipeline.mensagens.LancamentoConciliado;
import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class PortaGravacaoJpaTest {

    private static final LocalDate DIA = LocalDate.of(2026, 11, 9);

    @Autowired
    PortaGravacaoJpa porta;
    @Autowired
    ContaBancariaRepository contas;
    @Autowired
    ContatoRepository contatos;
    @Autowired
    TituloRepository titulos;
    @Autowired
    ImportacaoRepository importacoes;
    @Autowired
    LancamentoRepository lancamentos;
    @Autowired
    ItemQuarentenaRepository quarentena;
    @Autowired
    TransactionTemplate transacao;
    @Autowired
    JdbcTemplate jdbc;

    private Importacao importacao;
    private Titulo titulo;

    @BeforeEach
    void prepararImportacaoEmAndamento() {
        BancoDeTeste.limpar(jdbc);
        ContaBancaria conta = contas.save(new ContaBancaria("Banco Horizonte", "999", "0001", "12345-6", null));
        Contato cliente = contatos.save(new Contato("Café do Ponto", TipoContato.CLIENTE, List.of("Café do Ponto")));
        titulo = titulos.save(new Titulo(cliente, TipoTitulo.RECEBER, "NF 1021", "Receita de vendas",
                new BigDecimal("1250.00"), DIA));
        Importacao nova = new Importacao(conta, "extrato.ofx", "hash-" + System.nanoTime(), FormatoExtrato.OFX_1,
                DIA, DIA, Instant.now());
        nova.iniciarProcessamento();
        importacao = importacoes.save(nova);
    }

    @Test
    void gravaOLoteInteiroEBaixaOTituloConciliado() {
        porta.gravar(lote(conciliado(titulo.getVersao())));

        Importacao gravada = importacoes.findById(importacao.getId()).orElseThrow();
        assertThat(gravada.getStatus()).isEqualTo(StatusImportacao.CONCLUIDA);
        assertThat(gravada.getResumo().conciliadosAutomaticamente()).isEqualTo(1);
        assertThat(gravada.getResumo().quarentena()).isEqualTo(1);
        assertThat(quarentena.findByImportacaoIdOrderByLinha(importacao.getId())).singleElement()
                .satisfies(item -> assertThat(item.getMotivo()).isEqualTo("valor zero"));
        transacao.executeWithoutResult(status -> {
            Lancamento lancamento = gravadoPeloPipeline();
            assertThat(lancamento.getStatus()).isEqualTo(StatusLancamento.CONCILIADO);
            assertThat(lancamento.getOrigem()).isEqualTo(OrigemConciliacao.AUTOMATICA);
            assertThat(lancamento.getTitulo().getStatus()).isEqualTo(StatusTitulo.BAIXADO);
            assertThat(lancamento.getTitulo().getDataPagamento()).isEqualTo(DIA.minusDays(1)); // RN22
        });
    }

    @Test
    void tituloAlteradoDepoisDaFotografiaRebaixaAConciliacaoParaSugestao() { // T18, RN20
        long versaoDaFotografia = titulo.getVersao();
        Titulo alterado = tituloBaixadoPorOutraAcao();

        porta.gravar(lote(conciliado(versaoDaFotografia)));

        assertThat(alterado.getVersao()).isGreaterThan(versaoDaFotografia);
        transacao.executeWithoutResult(status -> {
            Lancamento lancamento = gravadoPeloPipeline();
            assertThat(lancamento.getStatus()).isEqualTo(StatusLancamento.SUGESTAO);
            assertThat(lancamento.getTitulo()).isNull();
            assertThat(lancamento.getCategoria()).isEqualTo("Regra");
            assertThat(lancamento.getSugestoes()).singleElement()
                    .satisfies(sugestao -> assertThat(sugestao.getPontuacao()).isEqualTo(96));
        });
        assertThat(importacoes.findById(importacao.getId()).orElseThrow().getResumo().sugestoes()).isEqualTo(1);
    }

    private Lancamento gravadoPeloPipeline() {
        return lancamentos.findAll().stream()
                .filter(lancamento -> lancamento.getImportacao().getId().equals(importacao.getId()))
                .filter(lancamento -> lancamento.getChave().equals("FITID:F1"))
                .findFirst().orElseThrow();
    }

    /** A manual reconciliation settled the bill after the reconciler took its snapshot. */
    private Titulo tituloBaixadoPorOutraAcao() {
        return transacao.execute(status -> {
            Lancamento manual = new Lancamento(importacao.getConta(), importacao, "MANUAL", null, DIA,
                    new BigDecimal("1250.00"), "DEPOSITO", "DEPOSITO", "Receita de vendas");
            manual.conciliarManualmente(titulos.findById(titulo.getId()).orElseThrow());
            lancamentos.save(manual);
            return manual.getTitulo();
        });
    }

    private LoteImportacao lote(LancamentoConciliado decisao) {
        return new LoteImportacao(importacao.getId(), List.of(decisao),
                List.of(new Rejeicao(8, "TRNAMT=0.00", "valor zero")), List.of());
    }

    private LancamentoConciliado conciliado(long versao) {
        LancamentoNormalizado dados = new LancamentoNormalizado(1, DIA.minusDays(1), new BigDecimal("1250.00"),
                "PIX RECEBIDO CAFE DO PONTO", "PIX RECEBIDO CAFE DO PONTO", "F1", "original", "FITID:F1");
        Candidato candidato = new Candidato(titulo.getId(), versao, 96);
        return new LancamentoConciliado(new LancamentoCategorizado(dados, "Regra", 4, false),
                StatusLancamento.CONCILIADO, OrigemConciliacao.AUTOMATICA, candidato, List.of(candidato),
                "Receita de vendas");
    }
}
