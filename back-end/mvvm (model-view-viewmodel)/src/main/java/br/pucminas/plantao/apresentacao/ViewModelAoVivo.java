package br.pucminas.plantao.apresentacao;

import br.pucminas.plantao.apresentacao.observavel.Propriedade;
import br.pucminas.plantao.modelo.eventos.BarramentoEventos;
import br.pucminas.plantao.modelo.eventos.EventoFila;
import br.pucminas.plantao.modelo.eventos.Inscricao;
import br.pucminas.plantao.modelo.excecoes.RegraNegocioException;
import br.pucminas.plantao.modelo.relogio.Relogio;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Section 9.4: the life of a ViewModel that follows the model. {@link #ativar()} subscribes to the events and to
 * the clock and loads the current state; {@link #desativar()} cancels both, so a closed tab leaves nothing
 * behind. Section 9.3: whatever the source of a change, the ViewModel asks the model for the state again.
 */
public abstract class ViewModelAoVivo {

    protected final Relogio relogio;
    private final BarramentoEventos barramento;
    private final List<Inscricao> inscricoes = new ArrayList<>();
    private final Propriedade<String> aviso = new Propriedade<>(null);

    protected ViewModelAoVivo(BarramentoEventos barramento, Relogio relogio) {
        this.barramento = barramento;
        this.relogio = relogio;
    }

    public synchronized void ativar() {
        if (ativo()) {
            return;
        }
        inscricoes.add(barramento.assinar(this::aoEventoDoModelo));
        if (acompanhaOTempo()) {
            inscricoes.add(relogio.aCadaTique(this::aoTique));
        }
        recarregar();
    }

    public synchronized void desativar() {
        inscricoes.forEach(Inscricao::cancelar);
        inscricoes.clear();
    }

    public synchronized boolean ativo() {
        return !inscricoes.isEmpty();
    }

    public synchronized void aoEventoDoModelo(EventoFila evento) {
        recarregar();
    }

    public synchronized void aoTique(Instant agora) {
        recalcular(agora);
    }

    /** A message for the person at the screen, when the model refused a command. */
    public Propriedade<String> aviso() {
        return aviso;
    }

    protected abstract void recarregar();

    /** The time-dependent texts; screens that do not follow the clock keep the default. */
    protected void recalcular(Instant agora) {
    }

    protected boolean acompanhaOTempo() {
        return false;
    }

    /** Runs a command of the model; a refusal becomes the {@link #aviso()} instead of an error page. */
    protected boolean executarNoModelo(Runnable acao) {
        aviso.definir(null);
        try {
            acao.run();
            return true;
        } catch (RegraNegocioException e) {
            aviso.definir(e.getMessage());
        } catch (AccessDeniedException e) {
            aviso.definir("Seu perfil não permite esta ação");
        }
        return false;
    }
}
