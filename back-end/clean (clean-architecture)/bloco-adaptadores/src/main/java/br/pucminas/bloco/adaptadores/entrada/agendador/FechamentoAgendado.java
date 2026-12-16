package br.pucminas.bloco.adaptadores.entrada.agendador;

import br.pucminas.bloco.casosdeuso.cadastro.ListarCondominios;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.fechamento.FecharMesERatear;
import br.pucminas.bloco.casosdeuso.fechamento.PedidoFechamento;
import br.pucminas.bloco.casosdeuso.portas.Relogio;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Section 9.3: on day 1 at 06:00, closes the previous month of every condominium. */
@Component
public class FechamentoAgendado {

    private static final Logger LOG = LoggerFactory.getLogger(FechamentoAgendado.class);

    private final ListarCondominios listarCondominios;
    private final FecharMesERatear fecharMesERatear;
    private final Relogio relogio;

    public FechamentoAgendado(ListarCondominios listarCondominios, FecharMesERatear fecharMesERatear,
                              Relogio relogio) {
        this.listarCondominios = listarCondominios;
        this.fecharMesERatear = fecharMesERatear;
        this.relogio = relogio;
    }

    @Scheduled(cron = "${bloco.agendador.fechamento}", zone = "${bloco.fuso}")
    public void rodarNoDia1() {
        Competencia anterior = Competencia.de(relogio.hoje()).anterior();
        Solicitante agendador = Solicitante.agendador();
        for (CondominioId condominio : listarCondominios.executar(agendador)) {
            try {
                fecharMesERatear.executar(new PedidoFechamento(agendador, condominio, anterior),
                        new ApresentadorFechamentoLog(condominio));
            } catch (RuntimeException e) {
                // One condominium failing must not stop the others.
                LOG.error("fechamento condominio={} competencia={} resultado=ERRO", condominio, anterior, e);
            }
        }
    }
}
