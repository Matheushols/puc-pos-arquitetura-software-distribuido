package br.pucminas.martelo.aplicacao;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.martelo.aplicacao.portas.Arremates;
import br.pucminas.martelo.aplicacao.portas.Habilitacoes;
import br.pucminas.martelo.aplicacao.portas.Lotes;
import br.pucminas.martelo.dominio.Arremate;
import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.Encerramento;
import br.pucminas.martelo.dominio.ErroDePregao;
import br.pucminas.martelo.dominio.Habilitacao;
import br.pucminas.martelo.dominio.Lote;
import br.pucminas.martelo.dominio.Participante;

/** The end of a lot, by the auctioneer or by the timer, and the way back to the queue. */
@Service
public class EncerrarLote {

    private final Lotes lotes;
    private final Habilitacoes habilitacoes;
    private final Arremates arremates;
    private final RegistroDoPregao registro;
    private final Clock relogio;

    EncerrarLote(Lotes lotes, Habilitacoes habilitacoes, Arremates arremates, RegistroDoPregao registro,
                 Clock relogio) {
        this.lotes = lotes;
        this.habilitacoes = habilitacoes;
        this.arremates = arremates;
        this.registro = registro;
        this.relogio = relogio;
    }

    @Transactional
    public void executar(String leilao, int numero) {
        encerrar(travar(leilao, numero), relogio.instant());
    }

    /** False when there is nothing to close, or when another instance is already closing it. */
    @Transactional
    public boolean encerrarProximoVencido() {
        Instant agora = relogio.instant();
        return lotes.travarVencido(agora).filter(lote -> lote.vencido(agora)).map(lote -> {
            encerrar(lote, agora);
            return true;
        }).orElse(false);
    }

    @Transactional
    public void repassar(String leilao, int numero) {
        Lote lote = travar(leilao, numero);
        lote.repassar();
        lotes.atualizar(lote);
    }

    private void encerrar(Lote lote, Instant agora) {
        Habilitacao doLider = habilitacaoDoLider(lote);
        Encerramento encerramento = lote.encerrar(agora, doLider);
        encerramento.arremate().ifPresent(arremate -> arrematar(lote, arremate, doLider, agora));
        registro.registrar(lote, encerramento.evento());
    }

    private Habilitacao habilitacaoDoLider(Lote lote) {
        Participante lider = lote.estado().lider();
        return lider == null ? null : habilitacoes.travar(lider.compradorId(), lote.leilao().id()).orElseThrow();
    }

    private void arrematar(Lote lote, Arremate arremate, Habilitacao doLider, Instant agora) {
        arremates.incluir(lote.id(), arremate, agora);
        habilitacoes.comprometer(doLider.comprometer(arremate));
    }

    private Lote travar(String leilao, int numero) {
        return lotes.travar(leilao, numero).orElseThrow(() -> new ErroDePregao(CodigoErro.LOTE_NAO_ENCONTRADO));
    }
}
