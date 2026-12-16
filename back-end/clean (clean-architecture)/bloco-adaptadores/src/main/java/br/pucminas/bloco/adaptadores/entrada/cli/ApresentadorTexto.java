package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.casosdeuso.comum.SaidaComum;

import java.io.PrintWriter;

/**
 * Base of the text presenters. Section 14.2: exit code 0 on success, 2 when the work was already done (a month
 * already closed or charged) and 1 for errors, so the commands can be used in scripts.
 */
public abstract class ApresentadorTexto implements SaidaComum {

    public static final int SUCESSO = 0;
    public static final int ERRO = 1;
    public static final int JA_FEITO = 2;

    protected final PrintWriter saida;
    protected final PrintWriter erros;
    private int codigoDeSaida = ERRO;

    protected ApresentadorTexto(PrintWriter saida, PrintWriter erros) {
        this.saida = saida;
        this.erros = erros;
    }

    protected void sucesso() {
        codigoDeSaida = SUCESSO;
        saida.flush();
    }

    protected void falha(int codigo, String mensagem) {
        codigoDeSaida = codigo;
        erros.println(mensagem);
        erros.flush();
    }

    @Override
    public void acessoNegado() {
        falha(ERRO, "Acesso negado: o token informado não permite esta operação");
    }

    @Override
    public void naoEncontrado(String recurso) {
        falha(ERRO, "Não encontrado: " + recurso);
    }

    public int codigoDeSaida() {
        return codigoDeSaida;
    }

    /** "Despesas ordinárias ........", always 28 characters wide. */
    protected static String rotulo(String texto) {
        StringBuilder linha = new StringBuilder(texto).append(' ');
        while (linha.length() < 28) linha.append('.');
        return linha.toString();
    }
}
