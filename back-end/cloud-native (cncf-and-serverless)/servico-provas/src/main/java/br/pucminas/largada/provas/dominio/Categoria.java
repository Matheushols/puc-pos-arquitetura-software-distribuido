package br.pucminas.largada.provas.dominio;

/** RN05: the race numbers of a category come from its own range, for example 1 to 12,000 in the 21 km. */
public record Categoria(String nome, int peitoDe, int peitoAte) {

    int tamanhoDaFaixa() {
        return peitoAte - peitoDe + 1;
    }

    boolean cruzaCom(Categoria outra) {
        return peitoDe <= outra.peitoAte && outra.peitoDe <= peitoAte;
    }
}
