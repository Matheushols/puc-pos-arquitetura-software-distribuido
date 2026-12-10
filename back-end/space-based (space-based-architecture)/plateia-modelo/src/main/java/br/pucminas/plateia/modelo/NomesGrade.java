package br.pucminas.plateia.modelo;

/** Names of the Hazelcast structures (section 9.1), shared by the units and the data reader. */
public final class NomesGrade {

    public static final String SHOWS = "shows";
    public static final String SETORES = "setores";
    public static final String LUGARES = "lugares";
    public static final String CONTADORES = "contadores";
    public static final String COTAS = "cotas";
    public static final String COTAS_CPF = "cotas-cpf";
    public static final String RESERVAS = "reservas";
    public static final String INGRESSOS = "ingressos";
    public static final String FILA = "fila";
    public static final String FILA_INDICE = "fila-indice";
    public static final String IDEMPOTENCIA = "idempotencia";
    public static final String PAGAMENTOS = "pagamentos";
    public static final String CONTROLE = "controle";
    /** Queue positions and admission line, one entry per show (the CP subsystem is not in the open source edition). */
    public static final String SEQUENCIAS = "sequencias";

    /** Key in CONTROLE that the data reader sets when the grid is loaded. */
    public static final String GRADE_PRONTA = "grade-pronta";

    private NomesGrade() {
    }

    public static String chaveCotaCpf(String showId, String hashCpf) {
        return showId + ":" + hashCpf;
    }

    public static String sequenciaFila(String showId) {
        return "sequencia-fila:" + showId;
    }

    public static String admitidosAte(String showId) {
        return "admitidos-ate:" + showId;
    }
}
