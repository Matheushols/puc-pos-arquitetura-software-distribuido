package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.entidades.AreaComum;
import br.pucminas.bloco.entidades.Categoria;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.FracaoIdeal;
import br.pucminas.bloco.entidades.ReservaId;
import br.pucminas.bloco.entidades.UnidadeId;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Section 16: format errors are the adapter's business. Text from the outside becomes a value here, or the
 * request ends with 400 before reaching a use case.
 */
public final class Entradas {

    private Entradas() {
    }

    public static CondominioId condominio(String texto) {
        return converter(() -> new CondominioId(texto), "condomínio", texto);
    }

    public static Competencia competencia(String texto) {
        return converter(() -> Competencia.de(texto), "competência (aaaa-mm)", texto);
    }

    public static UnidadeId unidade(String texto) {
        return converter(() -> UnidadeId.de(texto), "unidade", texto);
    }

    public static ReservaId reserva(String texto) {
        return converter(() -> ReservaId.de(texto), "reserva", texto);
    }

    public static LocalDate data(String texto) {
        return converter(() -> LocalDate.parse(texto), "data (aaaa-mm-dd)", texto);
    }

    public static FracaoIdeal fracao(String texto) {
        return converter(() -> FracaoIdeal.de(texto), "fração ideal", texto);
    }

    public static Categoria categoria(String texto) {
        return converter(() -> Categoria.valueOf(texto.toUpperCase(Locale.ROOT)), "categoria", texto);
    }

    /** "SALAO_FESTAS", or simply "salao" and "churrasqueira". */
    public static AreaComum area(String texto) {
        return converter(() -> switch (texto.toLowerCase(Locale.ROOT)) {
            case "salao", "salão" -> AreaComum.SALAO_FESTAS;
            default -> AreaComum.valueOf(texto.toUpperCase(Locale.ROOT));
        }, "área comum", texto);
    }

    public static Dinheiro dinheiro(BigDecimal valor) {
        return converter(() -> Dinheiro.de(valor), "valor (até duas casas decimais)", String.valueOf(valor));
    }

    private static <T> T converter(Supplier<T> conversao, String campo, String texto) {
        if (texto == null || texto.equals("null")) throw new EntradaInvalida(campo + " obrigatório(a)");
        try {
            return conversao.get();
        } catch (RuntimeException e) {
            throw new EntradaInvalida(campo + " inválido(a): " + texto);
        }
    }

    /** Becomes 400 in {@link TratadorDeErrosRest}. */
    public static class EntradaInvalida extends RuntimeException {
        public EntradaInvalida(String mensagem) {
            super(mensagem);
        }
    }
}
