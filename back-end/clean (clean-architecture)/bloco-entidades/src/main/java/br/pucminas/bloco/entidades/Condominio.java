package br.pucminas.bloco.entidades;

import java.math.BigDecimal;
import java.util.Objects;

/** A condominium and the rules of its convention used by the apportionment and the charges. */
public final class Condominio implements Entidade {

    public static final int DIA_DE_VENCIMENTO_PADRAO = 5;

    private final CondominioId id;
    private final String nome;
    private final String cidade;
    private final PoliticaFundo politicaFundo;
    private final int diaDeVencimento;
    private final PoliticaEncargos politicaEncargos;

    public Condominio(CondominioId id, String nome, String cidade, PoliticaFundo politicaFundo,
                      int diaDeVencimento, PoliticaEncargos politicaEncargos) {
        this.id = Objects.requireNonNull(id, "id");
        this.nome = exigirTexto(nome, "nome");
        this.cidade = exigirTexto(cidade, "cidade");
        this.politicaFundo = Objects.requireNonNull(politicaFundo, "politicaFundo");
        if (diaDeVencimento < 1 || diaDeVencimento > 28) {
            throw new IllegalArgumentException("o dia de vencimento deve ficar entre 1 e 28");
        }
        this.diaDeVencimento = diaDeVencimento;
        this.politicaEncargos = Objects.requireNonNull(politicaEncargos, "politicaEncargos");
    }

    /** RN02, RN06 and RN07 with the default values: 10% fund, due on day 5, 2% penalty and 1% a month. */
    public static Condominio comRegrasPadrao(CondominioId id, String nome, String cidade) {
        return new Condominio(id, nome, cidade, new PoliticaFundo(BigDecimal.TEN), DIA_DE_VENCIMENTO_PADRAO,
                PoliticaEncargos.codigoCivil());
    }

    private static String exigirTexto(String texto, String campo) {
        if (texto == null || texto.isBlank()) throw new IllegalArgumentException(campo + " obrigatório");
        return texto.strip();
    }

    public CondominioId id() {
        return id;
    }

    public String nome() {
        return nome;
    }

    public String cidade() {
        return cidade;
    }

    public PoliticaFundo politicaFundo() {
        return politicaFundo;
    }

    public int diaDeVencimento() {
        return diaDeVencimento;
    }

    public PoliticaEncargos politicaEncargos() {
        return politicaEncargos;
    }
}
