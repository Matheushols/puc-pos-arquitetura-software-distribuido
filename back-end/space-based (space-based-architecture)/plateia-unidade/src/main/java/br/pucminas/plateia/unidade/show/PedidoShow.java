package br.pucminas.plateia.unidade.show;

import br.pucminas.plateia.modelo.Bloco;
import br.pucminas.plateia.modelo.TipoSetor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** RF01: the show, its sectors, prices and the opening time, as the producer sends them. */
public record PedidoShow(
        @NotBlank @Pattern(regexp = "[a-z0-9-]{1,60}") String id,
        @NotBlank String nome,
        @NotBlank String local,
        @NotNull Instant abertura,
        @NotNull Instant inicio,
        @DecimalMin("0.00") BigDecimal taxaConveniencia,
        @NotEmpty @Valid List<PedidoSetor> setores) {

    /** Numbered sectors list their blocks; standing sectors only have a capacity. */
    public record PedidoSetor(
            @NotBlank @Pattern(regexp = "[A-Z0-9]{1,10}") String id,
            @NotBlank String nome,
            @NotNull TipoSetor tipo,
            @NotNull @DecimalMin("0.01") BigDecimal precoInteira,
            @Positive int capacidade,
            List<@Valid PedidoBloco> blocos) {
    }

    public record PedidoBloco(
            @NotBlank @Pattern(regexp = "[A-Z0-9]{1,5}") String nome,
            @Positive int filas,
            @Positive int lugaresPorFila) {

        Bloco paraBloco() {
            return new Bloco(nome, filas, lugaresPorFila);
        }
    }
}
