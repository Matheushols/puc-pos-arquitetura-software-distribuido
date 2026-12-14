package br.pucminas.chave.anuncios.aplicacao;

import br.pucminas.chave.anuncios.dominio.Anuncio;
import br.pucminas.chave.anuncios.dominio.Anuncios;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;
import br.pucminas.chave.linguagem.locacao.ContratoEncerrado;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Section 11.6: the ad changes after the lease, in its own transaction, reacting to the event. */
@Component
class ReacoesAosContratos {

    private final Anuncios anuncios;

    ReacoesAosContratos(Anuncios anuncios) {
        this.anuncios = anuncios;
    }

    @ApplicationModuleListener
    void contratoAssinado(ContratoAssinado evento) {
        Anuncio anuncio = anuncios.porId(evento.anuncioId())
                .orElseThrow(() -> new NaoEncontrado("Anúncio", evento.anuncioId()));
        anuncio.marcarAlugado(evento.contratoId());
        anuncios.salvar(anuncio);
    }

    @ApplicationModuleListener
    void contratoEncerrado(ContratoEncerrado evento) {
        anuncios.porId(evento.anuncioId()).ifPresent(anuncio -> {
            anuncio.desocupar(evento.contratoId());
            anuncios.salvar(anuncio);
        });
    }
}
