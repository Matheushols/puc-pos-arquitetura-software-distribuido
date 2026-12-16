package br.pucminas.bloco.entidades;

import java.util.ArrayList;
import java.util.List;

/** The Ipê Amarelo building of section 15: 20 standard apartments at 1/28 and 4 penthouses at 2/28. */
public final class Exemplo {

    public static final CondominioId IPE = new CondominioId("ipe");
    public static final Competencia DEZEMBRO = Competencia.de("2026-12");

    private Exemplo() {
    }

    public static List<Unidade> unidadesDoIpe() {
        List<Unidade> unidades = new ArrayList<>();
        for (int andar = 1; andar <= 5; andar++) {
            for (int final_ = 1; final_ <= 4; final_++) {
                unidades.add(unidade(andar * 100 + final_ + "", "1/28"));
            }
        }
        for (String cobertura : List.of("1101", "1102", "1201", "1202")) {
            unidades.add(unidade(cobertura, "2/28"));
        }
        return unidades;
    }

    public static Unidade unidade(String identificacao, String fracao) {
        return new Unidade(UnidadeId.novo(), IPE, identificacao, FracaoIdeal.de(fracao));
    }

    /** Section 15.2: R$ 18.600,00 in ordinary expenses. */
    public static List<Despesa> despesasDeDezembro() {
        return List.of(
                despesa(Categoria.AGUA_ESGOTO, "3850.00"),
                despesa(Categoria.ENERGIA, "1420.00"),
                despesa(Categoria.PORTARIA, "8900.00"),
                despesa(Categoria.LIMPEZA, "2600.00"),
                despesa(Categoria.MANUTENCAO, "980.00"),
                despesa(Categoria.SEGURO, "450.00"),
                despesa(Categoria.ADMINISTRACAO, "400.00"));
    }

    public static Despesa despesa(Categoria categoria, String valor) {
        return new Despesa(DespesaId.novo(), IPE, DEZEMBRO, categoria, null, Dinheiro.de(valor));
    }
}
