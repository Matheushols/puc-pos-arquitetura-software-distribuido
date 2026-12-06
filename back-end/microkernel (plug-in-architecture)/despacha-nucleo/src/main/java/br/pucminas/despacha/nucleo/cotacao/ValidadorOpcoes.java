package br.pucminas.despacha.nucleo.cotacao;

import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;
import br.pucminas.despacha.spi.OpcaoOferecida;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** RN12: protects the checkout from a faulty plugin by dropping, with a log entry, options that make no sense. */
public class ValidadorOpcoes {

    private static final Logger LOG = System.getLogger(ValidadorOpcoes.class.getName());

    public List<OpcaoFrete> validar(String pluginId, String transportadora, List<OpcaoOferecida> oferecidas) {
        List<OpcaoFrete> validas = new ArrayList<>();
        for (OpcaoOferecida oferecida : oferecidas) {
            if (valida(oferecida)) {
                BigDecimal preco = oferecida.preco().setScale(2, RoundingMode.HALF_UP);
                validas.add(OpcaoFrete.oferecida(pluginId, transportadora, oferecida.servico(), oferecida.modalidade(),
                        preco, oferecida.prazoDiasUteis()));
            } else {
                LOG.log(Level.WARNING, "Opção descartada do plugin {0}: {1}", pluginId, oferecida);
            }
        }
        return validas;
    }

    private static boolean valida(OpcaoOferecida opcao) {
        return opcao != null
                && opcao.preco() != null && opcao.preco().signum() >= 0
                && opcao.prazoDiasUteis() >= 1
                && opcao.modalidade() != null
                && opcao.servico() != null && !opcao.servico().isBlank();
    }
}
