package br.pucminas.chave.locacao.aplicacao;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.locacao.dominio.anuncio.AnunciosOfertados;
import br.pucminas.chave.locacao.dominio.proposta.Proposta;
import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import br.pucminas.chave.locacao.dominio.proposta.Propostas;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/** RF02: make, counter, accept or refuse a proposal. Loads, asks the aggregate, saves, publishes. */
@Service
public class Negociacao {

    private final Propostas propostas;
    private final AnunciosOfertados anuncios;
    private final ApplicationEventPublisher eventos;
    private final Clock relogio;

    Negociacao(Propostas propostas, AnunciosOfertados anuncios, ApplicationEventPublisher eventos, Clock relogio) {
        this.propostas = propostas;
        this.anuncios = anuncios;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    @Transactional
    public Proposta fazerProposta(AnuncioId anuncioId, PessoaId interessado, Dinheiro valor,
                                  LocalDate entradaDesejada) {
        var anuncio = anuncios.porId(anuncioId).orElseThrow(() -> new NaoEncontrado("Anúncio", anuncioId));
        Proposta proposta = Proposta.abrir(anuncio, interessado, valor, entradaDesejada, relogio.instant());
        propostas.salvar(proposta);
        return proposta;
    }

    @Transactional
    public Proposta contrapropor(PropostaId id, PessoaId solicitante, Dinheiro valor) {
        Proposta proposta = carregar(id);
        proposta.contrapropor(proposta.ladoDe(solicitante), valor, relogio.instant());
        propostas.salvar(proposta);
        return proposta;
    }

    @Transactional
    public Proposta aceitar(PropostaId id, PessoaId solicitante) {
        Proposta proposta = carregar(id);
        var aceita = proposta.aceitar(proposta.ladoDe(solicitante), relogio.instant());
        propostas.salvar(proposta);
        eventos.publishEvent(aceita);
        return proposta;
    }

    @Transactional
    public Proposta recusar(PropostaId id, PessoaId solicitante) {
        Proposta proposta = carregar(id);
        proposta.recusar(proposta.ladoDe(solicitante), relogio.instant());
        propostas.salvar(proposta);
        return proposta;
    }

    /** The parties see the proposal; the analyst too, to analyse the tenant. */
    @Transactional(readOnly = true)
    public Proposta consultar(PropostaId id, PessoaId solicitante, boolean analista) {
        Proposta proposta = carregar(id);
        if (!analista) proposta.ladoDe(solicitante);
        return proposta;
    }

    private Proposta carregar(PropostaId id) {
        return propostas.porId(id).orElseThrow(() -> new NaoEncontrado("Proposta", id));
    }
}
