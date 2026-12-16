package br.pucminas.bloco.adaptadores.entrada.agendador;

import br.pucminas.bloco.casosdeuso.cadastro.ListarCondominios;
import br.pucminas.bloco.casosdeuso.cobranca.EmitirCobrancas;
import br.pucminas.bloco.casosdeuso.cobranca.PedidoEmissao;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.portas.Relogio;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** On day 1, after the closing, issues the charges of the previous month of every condominium. */
@Component
public class EmissaoAgendada {

    private static final Logger LOG = LoggerFactory.getLogger(EmissaoAgendada.class);

    private final ListarCondominios listarCondominios;
    private final EmitirCobrancas emitirCobrancas;
    private final Relogio relogio;

    public EmissaoAgendada(ListarCondominios listarCondominios, EmitirCobrancas emitirCobrancas, Relogio relogio) {
        this.listarCondominios = listarCondominios;
        this.emitirCobrancas = emitirCobrancas;
        this.relogio = relogio;
    }

    @Scheduled(cron = "${bloco.agendador.emissao}", zone = "${bloco.fuso}")
    public void rodarNoDia1() {
        Competencia anterior = Competencia.de(relogio.hoje()).anterior();
        Solicitante agendador = Solicitante.agendador();
        for (CondominioId condominio : listarCondominios.executar(agendador)) {
            try {
                emitirCobrancas.executar(new PedidoEmissao(agendador, condominio, anterior),
                        new ApresentadorEmissaoLog(condominio));
            } catch (RuntimeException e) {
                LOG.error("emissao condominio={} competencia={} resultado=ERRO", condominio, anterior, e);
            }
        }
    }
}
