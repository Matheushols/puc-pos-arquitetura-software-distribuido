package br.pucminas.chave.locacao.aplicacao;

import br.pucminas.chave.linguagem.anuncios.AnuncioPublicado;
import br.pucminas.chave.linguagem.anuncios.AnuncioRetirado;
import br.pucminas.chave.linguagem.financeiro.CaucaoAcertada;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;
import br.pucminas.chave.locacao.dominio.anuncio.AnuncioOfertado;
import br.pucminas.chave.locacao.dominio.anuncio.AnunciosOfertados;
import br.pucminas.chave.locacao.dominio.contrato.Contrato;
import br.pucminas.chave.locacao.dominio.contrato.Contratos;
import br.pucminas.chave.locacao.dominio.eventos.PropostaAceita;
import br.pucminas.chave.locacao.dominio.proposta.Proposta;
import br.pucminas.chave.locacao.dominio.proposta.Propostas;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** What Locação does when something happens elsewhere, or in another of its own aggregates. */
@Component
class ReacoesDaLocacao {

    private final AnunciosOfertados anuncios;
    private final Propostas propostas;
    private final Contratos contratos;
    private final ApplicationEventPublisher eventos;
    private final TransactionTemplate transacaoPropria;

    ReacoesDaLocacao(AnunciosOfertados anuncios, Propostas propostas, Contratos contratos,
                     ApplicationEventPublisher eventos, PlatformTransactionManager transacoes) {
        this.anuncios = anuncios;
        this.propostas = propostas;
        this.contratos = contratos;
        this.eventos = eventos;
        this.transacaoPropria = new TransactionTemplate(transacoes);
        this.transacaoPropria.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @ApplicationModuleListener
    void anuncioPublicado(AnuncioPublicado evento) {
        anuncios.gravar(new AnuncioOfertado(evento.anuncioId(), evento.proprietario(), evento.valorPedido(), true));
    }

    @ApplicationModuleListener
    void anuncioRetirado(AnuncioRetirado evento) {
        anuncios.marcarIndisponivel(evento.anuncioId());
    }

    /** RN-A02 in the local copy: a rented ad takes no new proposals. */
    @ApplicationModuleListener
    void contratoAssinado(ContratoAssinado evento) {
        anuncios.marcarIndisponivel(evento.anuncioId());
    }

    /** RN-L03: every other proposal for the ad is closed, each one in its own transaction. */
    @ApplicationModuleListener
    void propostaAceita(PropostaAceita evento) {
        propostas.emNegociacaoDoAnuncio(evento.anuncioId()).stream()
                .filter(id -> !id.equals(evento.propostaId()))
                .forEach(id -> transacaoPropria.executeWithoutResult(status -> {
                    Proposta outra = propostas.porId(id).orElseThrow();
                    outra.encerrarPorOutraAceita();
                    propostas.salvar(outra);
                }));
    }

    /** Section 18.9: once the deposit is settled, the lease is closed. */
    @ApplicationModuleListener
    void caucaoAcertada(CaucaoAcertada evento) {
        contratos.porId(evento.contratoId()).ifPresent(contrato -> encerrar(contrato, evento));
    }

    private void encerrar(Contrato contrato, CaucaoAcertada evento) {
        contrato.encerrar(evento.data()).ifPresent(encerrado -> {
            contratos.salvar(contrato);
            eventos.publishEvent(encerrado);
        });
    }
}
