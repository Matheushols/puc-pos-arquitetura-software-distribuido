package br.pucminas.aval.credito.aplicacao;

import br.pucminas.aval.api.avisos.Aviso;
import br.pucminas.aval.api.credito.AberturaAnalise;
import br.pucminas.aval.comum.erros.AcessoNegadoException;
import br.pucminas.aval.comum.erros.ConflitoException;
import br.pucminas.aval.comum.erros.NaoEncontradoException;
import br.pucminas.aval.comum.seguranca.HashDeCpf;
import br.pucminas.aval.credito.aviso.Avisador;
import br.pucminas.aval.credito.dominio.AnaliseManual;
import br.pucminas.aval.credito.dominio.StatusAnalise;
import br.pucminas.aval.credito.persistencia.RepositorioAnalises;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** The analyst's queue (RN06, RN07, RF05). */
@Service
public class Analises {

    private final RepositorioAnalises repositorio;
    private final Avisador avisador;
    private final HashDeCpf hashDeCpf;
    private final Clock relogio;

    public Analises(RepositorioAnalises repositorio, Avisador avisador, HashDeCpf hashDeCpf, Clock relogio) {
        this.repositorio = repositorio;
        this.avisador = avisador;
        this.hashDeCpf = hashDeCpf;
        this.relogio = relogio;
    }

    public AnaliseManual abrir(AberturaAnalise abertura) {
        return repositorio.abrir(new AnaliseManual(UUID.randomUUID(), abertura.pedidoId(), hashDeCpf.de(abertura.cpf()),
                abertura.valor(), abertura.renda(), String.join("; ", abertura.motivos()), StatusAnalise.PENDENTE,
                null, null, relogio.instant(), null));
    }

    public List<AnaliseManual> comStatus(StatusAnalise status) {
        return repositorio.comStatus(status);
    }

    /**
     * Records the decision, then reports it. Sending the same decision again only repeats the notice: that is how the
     * analyst recovers when the notice could not be delivered.
     */
    public AnaliseManual decidir(UUID pedidoId, boolean aprovada, String parecer, String analista, String cpfDoAnalista) {
        AnaliseManual analise = repositorio.doPedido(pedidoId)
                .orElseThrow(() -> new NaoEncontradoException("Nenhuma análise para o pedido " + pedidoId + "."));
        if (analise.cpfHash().equals(hashDeCpf.de(cpfDoAnalista))) {
            throw new AcessoNegadoException("O analista não pode decidir o próprio pedido.");
        }
        StatusAnalise decisao = aprovada ? StatusAnalise.APROVADA : StatusAnalise.RECUSADA;
        if (!repositorio.concluir(pedidoId, decisao, analista, parecer, relogio.instant())) {
            AnaliseManual atual = repositorio.doPedido(pedidoId).orElseThrow();
            if (atual.status() != decisao || !analista.equals(atual.analista())) {
                throw new ConflitoException("A análise já está " + atual.status() + ".");
            }
        }
        AnaliseManual decidida = repositorio.doPedido(pedidoId).orElseThrow();
        avisador.avisar(Aviso.decisaoAnalista(pedidoId, aprovada, decidida.parecer()));
        return decidida;
    }

    /** RN07: the flow gave up waiting; the analysis leaves the queue. */
    public void expirar(UUID pedidoId) {
        repositorio.concluir(pedidoId, StatusAnalise.EXPIRADA, null, "Prazo de 24 h esgotado", relogio.instant());
    }
}
