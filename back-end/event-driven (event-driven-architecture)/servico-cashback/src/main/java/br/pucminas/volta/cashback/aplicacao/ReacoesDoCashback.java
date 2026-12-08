package br.pucminas.volta.cashback.aplicacao;

import br.pucminas.volta.cashback.dominio.AvaliacaoAntecipada;
import br.pucminas.volta.cashback.dominio.CreditoCashback;
import br.pucminas.volta.cashback.dominio.NivelLocal;
import br.pucminas.volta.cashback.persistencia.AvaliacaoAntecipadaRepository;
import br.pucminas.volta.cashback.persistencia.CreditoCashbackRepository;
import br.pucminas.volta.cashback.persistencia.NivelLocalRepository;
import br.pucminas.volta.cashback.persistencia.TravaDaCompra;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.antifraude.AnaliseConcluida;
import br.pucminas.volta.eventos.antifraude.CompraAvaliada;
import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraConfirmada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.eventos.engajamento.NivelAlterado;
import br.pucminas.volta.mensageria.consumo.EventoRejeitadoException;
import br.pucminas.volta.mensageria.publicacao.Publicador;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/**
 * RF06: one reaction per fact. Each runs inside the consumer transaction, so the new state and the event it
 * publishes are committed together, and the reaction to a repeated fact is applied only once.
 */
@Service
public class ReacoesDoCashback {

    private final CreditoCashbackRepository creditos;
    private final NivelLocalRepository niveis;
    private final AvaliacaoAntecipadaRepository antecipadas;
    private final TravaDaCompra trava;
    private final Publicador publicador;
    private final Clock relogio;

    public ReacoesDoCashback(CreditoCashbackRepository creditos, NivelLocalRepository niveis,
                             AvaliacaoAntecipadaRepository antecipadas, TravaDaCompra trava, Publicador publicador,
                             Clock relogio) {
        this.creditos = creditos;
        this.niveis = niveis;
        this.antecipadas = antecipadas;
        this.trava = trava;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    public void compraRegistrada(Envelope<CompraRegistrada> evento) {
        CompraRegistrada compra = evento.dados();
        trava.travar(compra.compraId());
        if (creditos.existsByCompraId(compra.compraId())) {
            return;
        }
        CreditoCashback credito = creditos.save(CreditoCashback.criar(compra.compraId(), compra.usuarioId(),
                compra.valor(), compra.percentualLoja(), compra.tetoLoja(), multiplicadorAtual(compra.usuarioId()),
                relogio.instant()));
        publicador.publicar(credito.pendenteCriado(), Causa.de(evento));
        aplicarAvaliacaoAntecipada(credito, evento);
    }

    public void compraAvaliada(Envelope<CompraAvaliada> evento) {
        CompraAvaliada avaliada = evento.dados();
        trava.travar(avaliada.compraId());
        creditos.findByCompraId(avaliada.compraId()).ifPresentOrElse(
                credito -> publicar(credito.registrarAvaliacao(avaliada.resultado(), relogio.instant()), evento),
                () -> antecipada(avaliada.compraId()).anotarResultado(avaliada.resultado()));
    }

    public void analiseConcluida(Envelope<AnaliseConcluida> evento) {
        AnaliseConcluida analise = evento.dados();
        trava.travar(analise.compraId());
        creditos.findByCompraId(analise.compraId()).ifPresentOrElse(
                credito -> publicar(credito.concluirAnalise(analise.aprovada(), relogio.instant()), evento),
                () -> antecipada(analise.compraId()).anotarAnalise(analise.aprovada()));
    }

    public void compraConfirmada(Envelope<CompraConfirmada> evento) {
        publicar(credito(evento.dados().compraId()).confirmarCompra(relogio.instant()), evento);
    }

    public void compraCancelada(Envelope<CompraCancelada> evento) {
        publicar(credito(evento.dados().compraId()).cancelarCompra(relogio.instant()), evento);
    }

    /** Section 7.4: keeps the local copy of the level; only future purchases use it (RN05). */
    public void nivelAlterado(Envelope<NivelAlterado> evento) {
        NivelAlterado nivel = evento.dados();
        niveis.findById(nivel.usuarioId()).ifPresentOrElse(
                local -> local.atualizar(nivel.multiplicador(), evento.ocorridoEm()),
                () -> niveis.save(new NivelLocal(nivel.usuarioId(), nivel.multiplicador(), evento.ocorridoEm())));
    }

    private BigDecimal multiplicadorAtual(UUID usuarioId) {
        return niveis.findById(usuarioId).map(NivelLocal::multiplicador).orElse(NivelLocal.MULTIPLICADOR_INICIAL);
    }

    private void aplicarAvaliacaoAntecipada(CreditoCashback credito, Envelope<CompraRegistrada> evento) {
        antecipadas.findById(credito.compraId()).ifPresent(antecipada -> {
            if (antecipada.resultado() != null) {
                publicar(credito.registrarAvaliacao(antecipada.resultado(), relogio.instant()), evento);
            }
            if (antecipada.analiseAprovada() != null) {
                publicar(credito.concluirAnalise(antecipada.analiseAprovada(), relogio.instant()), evento);
            }
            antecipadas.delete(antecipada);
        });
    }

    private AvaliacaoAntecipada antecipada(UUID compraId) {
        return antecipadas.findById(compraId)
                .orElseGet(() -> antecipadas.save(new AvaliacaoAntecipada(compraId, relogio.instant())));
    }

    /** Confirmation and cancellation share the topic and key of the registration, so the credit must exist. */
    private CreditoCashback credito(UUID compraId) {
        trava.travar(compraId);
        return creditos.findByCompraId(compraId).orElseThrow(() -> new EventoRejeitadoException(
                "Não há crédito para a compra " + compraId + ": CompraRegistrada não foi aplicada."));
    }

    private void publicar(Optional<Evento> resultado, Envelope<?> causa) {
        resultado.ifPresent(evento -> publicador.publicar(evento, Causa.de(causa)));
    }
}
