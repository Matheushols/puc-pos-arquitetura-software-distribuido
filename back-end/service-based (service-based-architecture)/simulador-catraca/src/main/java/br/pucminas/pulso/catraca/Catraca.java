package br.pucminas.pulso.catraca;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * A turnstile of one unit (RN13 and RN14): asks the Acesso service and waits up to 1 second;
 * without an answer it decides by its local list and keeps the pass to send later.
 */
public class Catraca {

    private static final Logger LOG = Logger.getLogger(Catraca.class.getName());

    private final ClienteAcesso acesso;
    private final DecisorLocal decisorLocal;
    private final Clock relogio;
    private final List<PassagemGuardada> guardadas = new ArrayList<>();
    private ListaLocal lista;

    public Catraca(String identificador, ClienteAcesso acesso, Clock relogio) {
        this.acesso = acesso;
        this.relogio = relogio;
        this.decisorLocal = new DecisorLocal(relogio.getZone());
        this.lista = ListaLocal.vazia(identificador);
    }

    public synchronized Decisao passar(String carteirinha) {
        Instant agora = relogio.instant();
        try {
            Decisao decisao = acesso.verificar(carteirinha);
            if (decisao.liberar()) {
                decisorLocal.registrarEntradaOnline(carteirinha, agora);
            }
            return decisao;
        } catch (AcessoIndisponivelException e) {
            LOG.warning(() -> "Acesso sem resposta, decidindo pela lista local: " + e.getMessage());
            Decisao decisao = decisorLocal.decidir(lista, carteirinha, agora);
            guardadas.add(new PassagemGuardada(carteirinha, agora, decisao.liberar(), decisao.motivo()));
            return decisao;
        }
    }

    /** Every 5 minutes: sends what was kept, then refreshes the list. Each part tries again next time on failure. */
    public synchronized void sincronizar() {
        if (!guardadas.isEmpty()) {
            try {
                acesso.enviarPassagens(List.copyOf(guardadas));
                guardadas.clear();
            } catch (AcessoIndisponivelException e) {
                LOG.warning(() -> "Passagens guardadas ficam para a próxima: " + e.getMessage());
            }
        }
        try {
            lista = acesso.baixarLista();
        } catch (AcessoIndisponivelException e) {
            LOG.warning(() -> "Mantendo a lista local de " + lista.geradaEm() + ": " + e.getMessage());
        }
    }

    public synchronized List<PassagemGuardada> passagensGuardadas() {
        return List.copyOf(guardadas);
    }

    public synchronized ListaLocal listaLocal() {
        return lista;
    }
}
