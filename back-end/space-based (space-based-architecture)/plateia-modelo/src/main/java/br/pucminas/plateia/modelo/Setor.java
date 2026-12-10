package br.pucminas.plateia.modelo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

/**
 * Reference data, replicated whole in every processing unit. Numbered sectors describe their seats by blocks,
 * so a row's seat ids can be computed instead of searched.
 */
public record Setor(
        String setorId,
        String showId,
        String nome,
        TipoSetor tipo,
        BigDecimal precoInteira,
        int capacidade,
        List<Bloco> blocos) implements Serializable {

    public Setor {
        blocos = blocos == null ? List.of() : List.copyOf(blocos);
    }

    public boolean numerado() {
        return tipo == TipoSetor.NUMERADO;
    }

    /** RN10: half price is 50% of the full price. */
    public BigDecimal precoMeia() {
        return precoInteira.divide(BigDecimal.TWO, 2, RoundingMode.HALF_UP);
    }

    public BigDecimal preco(TipoIngresso tipo) {
        return tipo == TipoIngresso.MEIA ? precoMeia() : precoInteira.setScale(2, RoundingMode.HALF_UP);
    }

    /** Row name as shown on the map, e.g. "C-12". */
    public static String nomeFila(String bloco, int fila) {
        return bloco + "-" + fila;
    }

    /** Numbered seat id, e.g. "CI-C-12-18". */
    public String idLugar(String fila, int numero) {
        return setorId + "-" + fila + "-" + numero;
    }

    /** Standing seat id created at the sale, e.g. "PISTA-000001". */
    public String idLugarPista(long sequencia) {
        return "%s-%06d".formatted(setorId, sequencia);
    }

    public Optional<Bloco> bloco(String nome) {
        return blocos.stream().filter(b -> b.nome().equals(nome)).findFirst();
    }

    /** Seat ids of one row, or empty when the row does not exist in this sector. */
    public List<String> lugaresDaFila(String fila) {
        int separador = fila.lastIndexOf('-');
        if (!numerado() || separador <= 0) {
            return List.of();
        }
        String nomeBloco = fila.substring(0, separador);
        int numeroFila;
        try {
            numeroFila = Integer.parseInt(fila.substring(separador + 1));
        } catch (NumberFormatException e) {
            return List.of();
        }
        return bloco(nomeBloco)
                .filter(b -> numeroFila >= 1 && numeroFila <= b.filas())
                .map(b -> java.util.stream.IntStream.rangeClosed(1, b.lugaresPorFila())
                        .mapToObj(numero -> idLugar(fila, numero))
                        .toList())
                .orElse(List.of());
    }
}
