package br.pucminas.lastro.aplicacao;

import br.pucminas.lastro.aplicacao.excecao.ArquivoGrandeDemaisException;
import br.pucminas.lastro.aplicacao.excecao.ArquivoJaImportadoException;
import br.pucminas.lastro.aplicacao.excecao.RecursoNaoEncontradoException;
import br.pucminas.lastro.dominio.ContaBancaria;
import br.pucminas.lastro.dominio.Hash;
import br.pucminas.lastro.dominio.Importacao;
import br.pucminas.lastro.dominio.ItemQuarentena;
import br.pucminas.lastro.persistencia.ContaBancariaRepository;
import br.pucminas.lastro.persistencia.ImportacaoRepository;
import br.pucminas.lastro.persistencia.ItemQuarentenaRepository;
import br.pucminas.lastro.persistencia.MetricaFiltroRepository;
import br.pucminas.lastro.pipeline.filtros.CabecalhoExtrato;
import br.pucminas.lastro.pipeline.filtros.LeitorExtrato;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * Receives a statement: checks RN01 to RN03 synchronously, so the client gets 409, 413, 415 or
 * 422 right away, and then runs the pipeline in the background (202 Accepted).
 */
@Service
public class ImportacaoService {

    private final ContaBancariaRepository contas;
    private final ImportacaoRepository importacoes;
    private final MetricaFiltroRepository metricas;
    private final ItemQuarentenaRepository quarentena;
    private final FabricaDeLeitores leitores;
    private final ProcessadorImportacao processador;
    private final Executor executor;
    private final LastroProperties propriedades;
    private final Clock relogio;

    public ImportacaoService(ContaBancariaRepository contas, ImportacaoRepository importacoes,
                             MetricaFiltroRepository metricas, ItemQuarentenaRepository quarentena,
                             FabricaDeLeitores leitores, ProcessadorImportacao processador,
                             @Qualifier("executorDeImportacoes") Executor executor, LastroProperties propriedades,
                             Clock relogio) {
        this.contas = contas;
        this.importacoes = importacoes;
        this.metricas = metricas;
        this.quarentena = quarentena;
        this.leitores = leitores;
        this.processador = processador;
        this.executor = executor;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    /** Not transactional on purpose: the import must be committed before the pipeline looks for it. */
    public Importacao receber(long contaId, String nomeArquivo, byte[] conteudo) {
        ContaBancaria conta = contas.findById(contaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta", contaId));
        long limite = propriedades.importacao().tamanhoMaximo().toBytes();
        if (conteudo.length > limite) {
            throw new ArquivoGrandeDemaisException(limite);
        }
        String sha256 = Hash.sha256(conteudo);
        importacoes.findByContaIdAndSha256(contaId, sha256).ifPresent(anterior -> {
            throw new ArquivoJaImportadoException(anterior.getId());
        });

        LeitorExtrato leitor = leitores.abrir(conta, conteudo);
        CabecalhoExtrato cabecalho = leitor.cabecalho();
        Importacao importacao = importacoes.save(new Importacao(conta, nomeSeguro(nomeArquivo), sha256,
                cabecalho.formato(), cabecalho.inicio(), cabecalho.fim(), Instant.now(relogio)));

        long importacaoId = importacao.getId();
        executor.execute(() -> processador.processar(importacaoId, leitor));
        return importacao;
    }

    @Transactional(readOnly = true)
    public ImportacaoDetalhada detalhar(long importacaoId) {
        Importacao importacao = importacoes.findById(importacaoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Importação", importacaoId));
        ContaBancaria conta = importacao.getConta();
        return new ImportacaoDetalhada(importacao, conta.getId(), conta.getApelido(),
                metricas.findByImportacaoIdOrderByOrdem(importacaoId));
    }

    @Transactional(readOnly = true)
    public List<ItemQuarentena> quarentena(long importacaoId) {
        if (!importacoes.existsById(importacaoId)) {
            throw new RecursoNaoEncontradoException("Importação", importacaoId);
        }
        return quarentena.findByImportacaoIdOrderByLinha(importacaoId);
    }

    /** The original name is kept only as text (path traversal, section 16). */
    private static String nomeSeguro(String nomeArquivo) {
        if (nomeArquivo == null || nomeArquivo.isBlank()) {
            return "extrato";
        }
        String semCaminho = nomeArquivo.replaceAll(".*[/\\\\]", "");
        return semCaminho.length() <= 255 ? semCaminho : semCaminho.substring(0, 255);
    }
}
