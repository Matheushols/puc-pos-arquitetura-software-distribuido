package br.pucminas.chave.locacao.aplicacao;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Notificador;
import br.pucminas.chave.linguagem.locacao.AluguelReajustado;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;
import br.pucminas.chave.linguagem.locacao.ContratoEncerrado;
import br.pucminas.chave.linguagem.locacao.RescisaoSolicitada;
import br.pucminas.chave.locacao.dominio.contrato.Contratos;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** E-mails to both parties about the lease (section 22.7, step 11). */
@Component
class AvisosDaLocacao {

    private final Contratos contratos;
    private final Notificador notificador;

    AvisosDaLocacao(Contratos contratos, Notificador notificador) {
        this.contratos = contratos;
        this.notificador = notificador;
    }

    @ApplicationModuleListener
    void contratoAssinado(ContratoAssinado evento) {
        String texto = "O contrato " + evento.contratoId() + " foi assinado por todas as partes e vale de "
                + evento.inicio() + " a " + evento.fim() + ". Aluguel: " + evento.aluguel().formatado() + ".";
        notificador.enviar(evento.proprietario(), "Contrato assinado", texto);
        notificador.enviar(evento.inquilino(), "Contrato assinado", texto);
    }

    @ApplicationModuleListener
    void aluguelReajustado(AluguelReajustado evento) {
        avisarPartes(evento.contratoId(), "Aluguel reajustado", "Em " + evento.data()
                + " o aluguel foi reajustado pelo " + evento.indice() + " acumulado de " + evento.percentual()
                + "%: de " + evento.valorAnterior().formatado() + " para " + evento.novoValor().formatado() + ".");
    }

    @ApplicationModuleListener
    void rescisaoSolicitada(RescisaoSolicitada evento) {
        avisarPartes(evento.contratoId(), "Rescisão solicitada", "A devolução do imóvel foi marcada para "
                + evento.devolucao() + ". Multa rescisória: " + evento.multa().formatado() + ".");
    }

    @ApplicationModuleListener
    void contratoEncerrado(ContratoEncerrado evento) {
        avisarPartes(evento.contratoId(), "Contrato encerrado", "O contrato foi encerrado em " + evento.data() + ".");
    }

    private void avisarPartes(ContratoId contratoId, String assunto, String texto) {
        contratos.porId(contratoId).ifPresent(contrato -> {
            notificador.enviar(contrato.partes().proprietario(), assunto, texto);
            notificador.enviar(contrato.partes().inquilino(), assunto, texto);
        });
    }
}
