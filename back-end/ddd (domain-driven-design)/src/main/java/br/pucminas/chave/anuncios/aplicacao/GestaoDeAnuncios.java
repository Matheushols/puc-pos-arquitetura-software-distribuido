package br.pucminas.chave.anuncios.aplicacao;

import br.pucminas.chave.anuncios.dominio.Anuncio;
import br.pucminas.chave.anuncios.dominio.Anuncios;
import br.pucminas.chave.anuncios.dominio.Caracteristicas;
import br.pucminas.chave.anuncios.dominio.ImovelJaAnunciado;
import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.Endereco;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.comum.PessoaId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Use cases of the owner: publish, withdraw and list again. No business rule here, only coordination. */
@Service
public class GestaoDeAnuncios {

    private final Anuncios anuncios;
    private final ApplicationEventPublisher eventos;

    GestaoDeAnuncios(Anuncios anuncios, ApplicationEventPublisher eventos) {
        this.anuncios = anuncios;
        this.eventos = eventos;
    }

    @Transactional
    public Anuncio publicar(PessoaId proprietario, Endereco endereco, Caracteristicas caracteristicas,
                            Dinheiro valorPedido) {
        if (anuncios.existeAtivoNoEndereco(endereco)) throw new ImovelJaAnunciado();
        Anuncio anuncio = Anuncio.publicar(proprietario, endereco, caracteristicas, valorPedido);
        anuncios.salvar(anuncio);
        eventos.publishEvent(anuncio.publicacao());
        return anuncio;
    }

    @Transactional
    public void retirar(AnuncioId id, PessoaId solicitante) {
        Anuncio anuncio = carregar(id);
        var retirado = anuncio.retirar(solicitante);
        anuncios.salvar(anuncio);
        eventos.publishEvent(retirado);
    }

    @Transactional
    public Anuncio republicar(AnuncioId id, PessoaId solicitante, Dinheiro novoValorPedido) {
        Anuncio anuncio = carregar(id);
        var publicado = anuncio.republicar(solicitante, novoValorPedido);
        anuncios.salvar(anuncio);
        eventos.publishEvent(publicado);
        return anuncio;
    }

    @Transactional(readOnly = true)
    public Anuncio consultar(AnuncioId id) {
        return carregar(id);
    }

    @Transactional(readOnly = true)
    public List<Anuncio> buscar(String cidade, Integer quartosMinimos) {
        return anuncios.disponiveis(cidade, quartosMinimos);
    }

    private Anuncio carregar(AnuncioId id) {
        return anuncios.porId(id).orElseThrow(() -> new NaoEncontrado("Anúncio", id));
    }
}
