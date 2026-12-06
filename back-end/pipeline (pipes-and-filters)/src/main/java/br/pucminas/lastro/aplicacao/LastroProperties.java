package br.pucminas.lastro.aplicacao;

import br.pucminas.lastro.pipeline.filtros.ParametrosConciliacao;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "lastro")
public record LastroProperties(Importacao importacao, Conciliacao conciliacao, String categoriaPadrao) {

    public record Importacao(int maxLancamentos, int capacidadeCano) {
    }

    public record Conciliacao(int janelaDias, int pontuacaoMinimaAutomatica, int pontosCandidato, int pontosNome,
                              int pontosDataMaximo, int perdaPorDia) {

        public ParametrosConciliacao parametros() {
            return new ParametrosConciliacao(janelaDias, pontuacaoMinimaAutomatica, pontosCandidato, pontosNome,
                    pontosDataMaximo, perdaPorDia);
        }
    }
}
