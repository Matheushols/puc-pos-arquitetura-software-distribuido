package br.pucminas.chave.vistorias.aplicacao;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.NaoEncontrado;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;
import br.pucminas.chave.linguagem.locacao.FimDoPrazoAlcancado;
import br.pucminas.chave.linguagem.locacao.RescisaoSolicitada;
import br.pucminas.chave.vistorias.dominio.TipoVistoria;
import br.pucminas.chave.vistorias.dominio.Vistoria;
import br.pucminas.chave.vistorias.dominio.Vistorias;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Vistorias follows the lease: the entry inspection when it is signed, the exit one when the move-out is known. */
@Component
class AgendaDeVistorias {

    private final Vistorias vistorias;

    AgendaDeVistorias(Vistorias vistorias) {
        this.vistorias = vistorias;
    }

    @ApplicationModuleListener
    void contratoAssinado(ContratoAssinado evento) {
        if (vistorias.doContrato(evento.contratoId(), TipoVistoria.ENTRADA).isPresent()) return;
        vistorias.salvar(Vistoria.agendarEntrada(evento.contratoId(), evento.inquilino(), evento.inicio()));
    }

    @ApplicationModuleListener
    void rescisaoSolicitada(RescisaoSolicitada evento) {
        agendarSaida(evento.contratoId(), evento.devolucao());
    }

    @ApplicationModuleListener
    void fimDoPrazo(FimDoPrazoAlcancado evento) {
        agendarSaida(evento.contratoId(), evento.devolucao());
    }

    private void agendarSaida(ContratoId contratoId, LocalDate devolucao) {
        if (vistorias.doContrato(contratoId, TipoVistoria.SAIDA).isPresent()) return;
        Vistoria entrada = vistorias.doContrato(contratoId, TipoVistoria.ENTRADA)
                .orElseThrow(() -> new NaoEncontrado("Vistoria de entrada do contrato", contratoId));
        vistorias.salvar(Vistoria.agendarSaida(contratoId, entrada.inquilino(), devolucao));
    }
}
