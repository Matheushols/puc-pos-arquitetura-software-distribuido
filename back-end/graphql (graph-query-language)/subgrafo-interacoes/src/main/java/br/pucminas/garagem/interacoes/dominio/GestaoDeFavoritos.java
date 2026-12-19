package br.pucminas.garagem.interacoes.dominio;

import java.time.Clock;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GestaoDeFavoritos {

    private final AnunciosRef anuncios;
    private final Favoritos favoritos;
    private final Clock relogio;

    public GestaoDeFavoritos(AnunciosRef anuncios, Favoritos favoritos, Clock relogio) {
        this.anuncios = anuncios;
        this.favoritos = favoritos;
        this.relogio = relogio;
    }

    /** Locks the copy of the ad: a price drop either comes before, or finds the new favorite. */
    @Transactional
    public Resultado<UUID> favoritar(UUID compradorId, UUID anuncioId) {
        return anuncios.travar(anuncioId).filter(AnuncioRef::ativo)
                .map(anuncio -> {
                    favoritos.incluir(new Favorito(compradorId, anuncioId, anuncio.precoAtual(), relogio.instant()));
                    return Resultado.ok(anuncioId);
                })
                .orElseGet(() -> Resultado.recusado(new Violacao(null, CodigoErro.ANUNCIO_INDISPONIVEL,
                        "Anúncio não encontrado ou fora do ar")));
    }

    @Transactional
    public Resultado<UUID> desfavoritar(UUID compradorId, UUID anuncioId) {
        favoritos.remover(compradorId, anuncioId);
        return Resultado.ok(anuncioId);
    }
}
