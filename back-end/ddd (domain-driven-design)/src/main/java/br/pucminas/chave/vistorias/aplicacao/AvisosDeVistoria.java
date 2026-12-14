package br.pucminas.chave.vistorias.aplicacao;

import br.pucminas.chave.comum.Notificador;
import br.pucminas.chave.linguagem.vistorias.VistoriaDeSaidaConcluida;
import br.pucminas.chave.vistorias.dominio.TipoVistoria;
import br.pucminas.chave.vistorias.dominio.Vistorias;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** Tells the tenant which repairs of the exit inspection go into the settlement. */
@Component
class AvisosDeVistoria {

    private final Vistorias vistorias;
    private final Notificador notificador;

    AvisosDeVistoria(Vistorias vistorias, Notificador notificador) {
        this.vistorias = vistorias;
        this.notificador = notificador;
    }

    @ApplicationModuleListener
    void saidaConcluida(VistoriaDeSaidaConcluida evento) {
        vistorias.doContrato(evento.contratoId(), TipoVistoria.SAIDA).ifPresent(saida -> {
            StringBuilder texto = new StringBuilder("A vistoria de saída foi concluída.");
            evento.reparos().forEach(r -> texto.append("\n- ").append(r.descricao()).append(": ")
                    .append(r.orcamento().formatado()));
            if (evento.reparosContestados() > 0) {
                texto.append("\n").append(evento.reparosContestados())
                        .append(" reparo(s) contestado(s) fica(m) fora do acerto até a decisão.");
            }
            notificador.enviar(saida.inquilino(), "Vistoria de saída concluída", texto.toString());
        });
    }
}
