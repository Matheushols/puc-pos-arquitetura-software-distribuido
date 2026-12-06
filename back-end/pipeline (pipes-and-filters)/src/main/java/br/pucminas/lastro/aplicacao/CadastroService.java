package br.pucminas.lastro.aplicacao;

import br.pucminas.lastro.aplicacao.comando.NovaConta;
import br.pucminas.lastro.aplicacao.comando.NovaRegra;
import br.pucminas.lastro.aplicacao.comando.NovoContato;
import br.pucminas.lastro.aplicacao.comando.NovoTitulo;
import br.pucminas.lastro.aplicacao.excecao.OrdemDeRegrasInvalidaException;
import br.pucminas.lastro.aplicacao.excecao.RecursoNaoEncontradoException;
import br.pucminas.lastro.dominio.ContaBancaria;
import br.pucminas.lastro.dominio.Contato;
import br.pucminas.lastro.dominio.RegraCategorizacao;
import br.pucminas.lastro.dominio.StatusTitulo;
import br.pucminas.lastro.dominio.Titulo;
import br.pucminas.lastro.persistencia.ContaBancariaRepository;
import br.pucminas.lastro.persistencia.ContatoRepository;
import br.pucminas.lastro.persistencia.RegraCategorizacaoRepository;
import br.pucminas.lastro.persistencia.TituloRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** RF01 to RF05: the registrations the pipeline reads from. They live outside the pipeline. */
@Service
public class CadastroService {

    private final ContaBancariaRepository contas;
    private final ContatoRepository contatos;
    private final TituloRepository titulos;
    private final RegraCategorizacaoRepository regras;

    public CadastroService(ContaBancariaRepository contas, ContatoRepository contatos, TituloRepository titulos,
                           RegraCategorizacaoRepository regras) {
        this.contas = contas;
        this.contatos = contatos;
        this.titulos = titulos;
        this.regras = regras;
    }

    @Transactional
    public ContaBancaria cadastrarConta(NovaConta nova) {
        return contas.save(new ContaBancaria(nova.apelido(), nova.codigoBanco(), nova.agencia(), nova.numero(),
                nova.layoutCsv()));
    }

    @Transactional(readOnly = true)
    public ContaBancaria buscarConta(long id) {
        return contas.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Conta", id));
    }

    @Transactional
    public Contato cadastrarContato(NovoContato novo) {
        return contatos.save(new Contato(novo.nome(), novo.tipo(), novo.nomesNoExtrato()));
    }

    @Transactional
    public Titulo cadastrarTitulo(NovoTitulo novo) {
        Contato contato = contatos.findById(novo.contatoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Contato", novo.contatoId()));
        return titulos.save(new Titulo(contato, novo.tipo(), novo.descricao(), novo.categoria(), novo.valor(),
                novo.vencimento()));
    }

    @Transactional(readOnly = true)
    public List<Titulo> listarTitulos(StatusTitulo status, LocalDate venceDe, LocalDate venceAte) {
        return titulos.buscar(status, venceDe, venceAte);
    }

    /** Without a priority, the new rule goes to the end of the list. */
    @Transactional
    public RegraCategorizacao cadastrarRegra(NovaRegra nova) {
        int prioridade = nova.prioridade() != null ? nova.prioridade() : regras.maiorPrioridade() + 1;
        return regras.save(new RegraCategorizacao(nova.texto(), nova.sentido(), nova.categoria(), prioridade,
                nova.registrarSemTitulo()));
    }

    @Transactional(readOnly = true)
    public List<RegraCategorizacao> listarRegras() {
        return regras.findAllByOrderByPrioridadeAscIdAsc();
    }

    /** RF05: the position in the list becomes the priority, starting at 1. */
    @Transactional
    public void reordenarRegras(List<Long> ids) {
        Map<Long, RegraCategorizacao> existentes = regras.findAll().stream()
                .collect(Collectors.toMap(RegraCategorizacao::getId, Function.identity()));
        if (ids.size() != existentes.size() || !new HashSet<>(ids).equals(existentes.keySet())) {
            throw new OrdemDeRegrasInvalidaException();
        }
        for (int posicao = 0; posicao < ids.size(); posicao++) {
            existentes.get(ids.get(posicao)).priorizar(posicao + 1);
        }
    }
}
