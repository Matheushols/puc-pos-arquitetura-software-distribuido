package br.pucminas.rotaviva.central.regras;

import java.time.Duration;
import java.time.Instant;

/**
 * RN11 and the order life cycle of section 15.2: an order delivered and not confirmed in 5 minutes is
 * sent again; after the third send without an answer it is escalated to the operator. When the channel is
 * closed at the time of the new attempt, the order goes back to PENDENTE and is delivered on reconnection (RN12).
 */
public final class PoliticaDeReenvio {

    public enum Decisao { AGUARDAR, REENVIAR, VOLTAR_A_PENDENTE, ESCALAR }

    private final Duration reenvioApos;
    private final int enviosMaximos;

    public PoliticaDeReenvio(Duration reenvioApos, int enviosMaximos) {
        this.reenvioApos = reenvioApos;
        this.enviosMaximos = enviosMaximos;
    }

    /** For an order in ENTREGUE: what to do now. */
    public Decisao decidir(int envios, Instant enviadaEm, Instant agora, boolean canalAberto) {
        if (Duration.between(enviadaEm, agora).compareTo(reenvioApos) < 0) {
            return Decisao.AGUARDAR;
        }
        if (envios >= enviosMaximos) {
            return Decisao.ESCALAR;
        }
        return canalAberto ? Decisao.REENVIAR : Decisao.VOLTAR_A_PENDENTE;
    }
}
