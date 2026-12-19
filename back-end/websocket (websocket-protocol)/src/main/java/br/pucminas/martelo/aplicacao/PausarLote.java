package br.pucminas.martelo.aplicacao;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.pucminas.martelo.aplicacao.portas.Lotes;
import br.pucminas.martelo.dominio.CodigoErro;
import br.pucminas.martelo.dominio.ErroDePregao;
import br.pucminas.martelo.dominio.Lote;

/** RN10. */
@Service
public class PausarLote {

    private final Lotes lotes;
    private final RegistroDoPregao registro;
    private final Clock relogio;

    PausarLote(Lotes lotes, RegistroDoPregao registro, Clock relogio) {
        this.lotes = lotes;
        this.registro = registro;
        this.relogio = relogio;
    }

    @Transactional
    public void pausar(String leilao, int numero) {
        Lote lote = travar(leilao, numero);
        registro.registrar(lote, lote.pausar(relogio.instant()));
    }

    @Transactional
    public void retomar(String leilao, int numero) {
        Lote lote = travar(leilao, numero);
        registro.registrar(lote, lote.retomar(relogio.instant()));
    }

    private Lote travar(String leilao, int numero) {
        return lotes.travar(leilao, numero).orElseThrow(() -> new ErroDePregao(CodigoErro.LOTE_NAO_ENCONTRADO));
    }
}
