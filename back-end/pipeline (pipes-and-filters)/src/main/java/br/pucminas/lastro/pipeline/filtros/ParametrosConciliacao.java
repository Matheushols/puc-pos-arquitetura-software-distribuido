package br.pucminas.lastro.pipeline.filtros;

/** The numbers of RN15 to RN17, kept in configuration so they can change without touching the filter. */
public record ParametrosConciliacao(int janelaDias, int pontuacaoMinimaAutomatica, int pontosCandidato,
                                    int pontosNome, int pontosDataMaximo, int perdaPorDia) {

    public static final ParametrosConciliacao PADRAO = new ParametrosConciliacao(5, 80, 50, 30, 20, 4);
}
