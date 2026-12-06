package br.pucminas.lastro.aplicacao;

import br.pucminas.lastro.dominio.Contato;
import br.pucminas.lastro.dominio.Importacao;
import br.pucminas.lastro.dominio.StatusTitulo;
import br.pucminas.lastro.dominio.Titulo;
import br.pucminas.lastro.persistencia.ImportacaoRepository;
import br.pucminas.lastro.persistencia.LancamentoRepository;
import br.pucminas.lastro.persistencia.RegraCategorizacaoRepository;
import br.pucminas.lastro.persistencia.TituloRepository;
import br.pucminas.lastro.pipeline.filtros.CabecalhoExtrato;
import br.pucminas.lastro.pipeline.filtros.Categorizador;
import br.pucminas.lastro.pipeline.filtros.Conciliador;
import br.pucminas.lastro.pipeline.filtros.Deduplicador;
import br.pucminas.lastro.pipeline.filtros.Gravador;
import br.pucminas.lastro.pipeline.filtros.GravadorQuarentena;
import br.pucminas.lastro.pipeline.filtros.LeitorExtrato;
import br.pucminas.lastro.pipeline.filtros.Normalizador;
import br.pucminas.lastro.pipeline.filtros.PortaGravacao;
import br.pucminas.lastro.pipeline.filtros.RegraDeCategoria;
import br.pucminas.lastro.pipeline.filtros.TituloEmAberto;
import br.pucminas.lastro.pipeline.filtros.Validador;
import br.pucminas.lastro.pipeline.nucleo.FalhaNoPipeline;
import br.pucminas.lastro.pipeline.nucleo.MetricasFiltro;
import br.pucminas.lastro.pipeline.nucleo.Pipeline;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Builds the seven-filter pipeline for one import, runs it and records the outcome. Logs carry
 * only identifiers, never the history or names in the statement (LGPD, section 6.2).
 */
@Component
public class ProcessadorImportacao {

    static final String GRAVADOR = "Gravador";

    private static final Logger LOG = LoggerFactory.getLogger(ProcessadorImportacao.class);

    private final ImportacaoRepository importacoes;
    private final LancamentoRepository lancamentos;
    private final RegraCategorizacaoRepository regras;
    private final TituloRepository titulos;
    private final PortaGravacao porta;
    private final LastroProperties propriedades;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public ProcessadorImportacao(ImportacaoRepository importacoes, LancamentoRepository lancamentos,
                                 RegraCategorizacaoRepository regras, TituloRepository titulos, PortaGravacao porta,
                                 LastroProperties propriedades, TransactionTemplate transacao, Clock relogio) {
        this.importacoes = importacoes;
        this.lancamentos = lancamentos;
        this.regras = regras;
        this.titulos = titulos;
        this.porta = porta;
        this.propriedades = propriedades;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public void processar(long importacaoId, LeitorExtrato leitor) {
        try {
            Fotografia fotografia = transacao.execute(status -> iniciar(importacaoId, leitor.cabecalho()));
            Gravador gravador = new Gravador(importacaoId, porta);
            GravadorQuarentena quarentena = new GravadorQuarentena();
            List<MetricasFiltro> metricas = montar(leitor, fotografia, gravador, quarentena).executar();
            gravador.confirmar(quarentena.rejeicoes(), metricas);
            LOG.info("Importação {} concluída", importacaoId);
        } catch (FalhaNoPipeline falha) {
            LOG.error("Importação {} falhou no filtro {}", importacaoId, falha.filtro(), falha.getCause());
            falhar(importacaoId, falha.filtro());
        } catch (RuntimeException erro) {
            LOG.error("Importação {} falhou ao gravar", importacaoId, erro);
            falhar(importacaoId, GRAVADOR);
        }
    }

    private Pipeline montar(LeitorExtrato leitor, Fotografia fotografia, Gravador gravador,
                            GravadorQuarentena quarentena) {
        CabecalhoExtrato cabecalho = leitor.cabecalho();
        return Pipeline.comecandoPor(leitor)
                .depois(new Normalizador(cabecalho.padraoData()))
                .depois(new Validador(cabecalho.inicio(), cabecalho.fim()))
                .depois(new Deduplicador(fotografia.contaId(), fotografia.chavesGravadas()))
                .depois(new Categorizador(fotografia.regras(), propriedades.categoriaPadrao()))
                .depois(new Conciliador(fotografia.titulos(), propriedades.conciliacao().parametros()))
                .desviandoPara(quarentena)
                .comCapacidadeDosCanos(propriedades.importacao().capacidadeCano())
                .terminandoEm(gravador);
    }

    /** Marks the import as running and takes what the filters need, so they never touch the database. */
    private Fotografia iniciar(long importacaoId, CabecalhoExtrato cabecalho) {
        Importacao importacao = importacoes.findById(importacaoId).orElseThrow();
        importacao.iniciarProcessamento();
        long contaId = importacao.getConta().getId();
        return new Fotografia(contaId, chavesGravadas(contaId, cabecalho), regrasOrdenadas(), titulosEmAberto());
    }

    /** Keys around the statement's period, with the reconciliation window as a margin on both sides. */
    private Set<String> chavesGravadas(long contaId, CabecalhoExtrato cabecalho) {
        if (cabecalho.inicio() == null || cabecalho.fim() == null) {
            return lancamentos.chavesDaConta(contaId);
        }
        int folga = propriedades.conciliacao().janelaDias();
        LocalDate de = cabecalho.inicio().minusDays(folga);
        LocalDate ate = cabecalho.fim().plusDays(folga);
        return lancamentos.chavesNoPeriodo(contaId, de, ate);
    }

    private List<RegraDeCategoria> regrasOrdenadas() {
        return regras.findAllByOrderByPrioridadeAscIdAsc().stream()
                .map(regra -> new RegraDeCategoria(regra.getTexto(), regra.getSentido(), regra.getCategoria(),
                        regra.getPrioridade(), regra.isRegistrarSemTitulo()))
                .toList();
    }

    private List<TituloEmAberto> titulosEmAberto() {
        return titulos.findByStatus(StatusTitulo.ABERTO).stream().map(ProcessadorImportacao::fotografar).toList();
    }

    private static TituloEmAberto fotografar(Titulo titulo) {
        Contato contato = titulo.getContato();
        return new TituloEmAberto(titulo.getId(), titulo.getVersao(), titulo.getTipo(), titulo.getValor(),
                titulo.getVencimento(), titulo.getCategoria(), contato.getNomesNoExtrato());
    }

    private void falhar(long importacaoId, String filtro) {
        transacao.executeWithoutResult(status -> importacoes.findById(importacaoId)
                .ifPresent(importacao -> importacao.falhar(filtro, Instant.now(relogio))));
    }

    private record Fotografia(long contaId, Set<String> chavesGravadas, List<RegraDeCategoria> regras,
                              List<TituloEmAberto> titulos) {
    }
}
