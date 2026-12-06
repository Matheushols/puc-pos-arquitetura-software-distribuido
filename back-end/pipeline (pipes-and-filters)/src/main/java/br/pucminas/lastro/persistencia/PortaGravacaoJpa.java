package br.pucminas.lastro.persistencia;

import br.pucminas.lastro.dominio.ContaBancaria;
import br.pucminas.lastro.dominio.Importacao;
import br.pucminas.lastro.dominio.ItemQuarentena;
import br.pucminas.lastro.dominio.Lancamento;
import br.pucminas.lastro.dominio.MetricaFiltro;
import br.pucminas.lastro.dominio.ResumoImportacao;
import br.pucminas.lastro.dominio.StatusLancamento;
import br.pucminas.lastro.dominio.Titulo;
import br.pucminas.lastro.pipeline.filtros.LoteImportacao;
import br.pucminas.lastro.pipeline.filtros.PortaGravacao;
import br.pucminas.lastro.pipeline.mensagens.Candidato;
import br.pucminas.lastro.pipeline.mensagens.LancamentoConciliado;
import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import br.pucminas.lastro.pipeline.nucleo.MetricasFiltro;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class PortaGravacaoJpa implements PortaGravacao {

    private static final int TAMANHO_HISTORICO = 255;
    private static final int TAMANHO_CONTEUDO_ORIGINAL = 1000;

    private final ImportacaoRepository importacoes;
    private final LancamentoRepository lancamentos;
    private final TituloRepository titulos;
    private final ItemQuarentenaRepository quarentena;
    private final MetricaFiltroRepository metricas;
    private final Clock relogio;

    public PortaGravacaoJpa(ImportacaoRepository importacoes, LancamentoRepository lancamentos,
                            TituloRepository titulos, ItemQuarentenaRepository quarentena,
                            MetricaFiltroRepository metricas, Clock relogio) {
        this.importacoes = importacoes;
        this.lancamentos = lancamentos;
        this.titulos = titulos;
        this.quarentena = quarentena;
        this.metricas = metricas;
        this.relogio = relogio;
    }

    @Override
    @Transactional
    public void gravar(LoteImportacao lote) {
        Importacao importacao = importacoes.findById(lote.importacaoId()).orElseThrow();
        Map<StatusLancamento, Integer> porStatus = new EnumMap<>(StatusLancamento.class);
        for (LancamentoConciliado decisao : lote.lancamentos()) {
            Lancamento lancamento = gravarLancamento(importacao, decisao);
            porStatus.merge(lancamento.getStatus(), 1, Integer::sum);
        }
        lote.quarentena().forEach(rejeicao -> quarentena.save(itemQuarentena(importacao, rejeicao)));
        lote.metricas().forEach(metrica -> metricas.save(metricaFiltro(importacao, metrica)));
        importacao.concluir(resumo(lote, porStatus), Instant.now(relogio));
    }

    private Lancamento gravarLancamento(Importacao importacao, LancamentoConciliado decisao) {
        LancamentoConciliado efetiva = confirmarTituloEscolhido(decisao);
        Lancamento lancamento = novoLancamento(importacao.getConta(), importacao, efetiva);
        aplicar(lancamento, efetiva);
        return lancamentos.save(lancamento);
    }

    /** RN20: if the chosen bill changed since the snapshot, the reconciliation becomes a suggestion. */
    private LancamentoConciliado confirmarTituloEscolhido(LancamentoConciliado decisao) {
        if (decisao.status() != StatusLancamento.CONCILIADO) {
            return decisao;
        }
        Candidato escolhido = decisao.escolhido();
        Titulo titulo = titulos.findById(escolhido.tituloId()).orElseThrow();
        return titulo.continuaAbertoDesde(escolhido.versao()) ? decisao : decisao.rebaixadoParaSugestao();
    }

    private void aplicar(Lancamento lancamento, LancamentoConciliado decisao) {
        switch (decisao.status()) {
            case CONCILIADO -> lancamento.conciliarAutomaticamente(
                    titulos.getReferenceById(decisao.escolhido().tituloId()), decisao.escolhido().pontuacao());
            case REGISTRADO_SEM_TITULO -> lancamento.registrarSemTitulo(decisao.categoria(), decisao.origem());
            case SUGESTAO -> lancamento.sugerir(
                    decisao.candidatos().stream().map(candidato -> titulos.getReferenceById(candidato.tituloId())).toList(),
                    decisao.candidatos().stream().map(Candidato::pontuacao).toList());
            case PENDENTE -> {
                // A new entry already starts pending.
            }
        }
    }

    private static Lancamento novoLancamento(ContaBancaria conta, Importacao importacao, LancamentoConciliado decisao) {
        LancamentoNormalizado dados = decisao.lancamento();
        return new Lancamento(conta, importacao, dados.chave(), dados.fitid(), dados.data(), dados.valor(),
                limitar(dados.historico() == null ? "" : dados.historico(), TAMANHO_HISTORICO),
                limitar(dados.historicoNormalizado(), TAMANHO_HISTORICO), decisao.categorizado().categoria());
    }

    private static ItemQuarentena itemQuarentena(Importacao importacao, Rejeicao rejeicao) {
        return new ItemQuarentena(importacao, rejeicao.linha(),
                limitar(rejeicao.conteudoOriginal(), TAMANHO_CONTEUDO_ORIGINAL), rejeicao.motivo());
    }

    private static MetricaFiltro metricaFiltro(Importacao importacao, MetricasFiltro metrica) {
        return new MetricaFiltro(importacao, metrica.ordem(), metrica.filtro(), metrica.entradas(), metrica.saidas(),
                metrica.descartes(), metrica.duracaoMs());
    }

    private static ResumoImportacao resumo(LoteImportacao lote, Map<StatusLancamento, Integer> porStatus) {
        return new ResumoImportacao(lote.lidos(), lote.quarentena().size(), lote.duplicados(),
                porStatus.getOrDefault(StatusLancamento.CONCILIADO, 0),
                porStatus.getOrDefault(StatusLancamento.REGISTRADO_SEM_TITULO, 0),
                porStatus.getOrDefault(StatusLancamento.SUGESTAO, 0),
                porStatus.getOrDefault(StatusLancamento.PENDENTE, 0));
    }

    private static String limitar(String texto, int tamanho) {
        return texto.length() <= tamanho ? texto : texto.substring(0, tamanho);
    }
}
