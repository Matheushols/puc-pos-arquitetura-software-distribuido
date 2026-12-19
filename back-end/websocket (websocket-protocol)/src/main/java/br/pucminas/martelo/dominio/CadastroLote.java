package br.pucminas.martelo.dominio;

import java.math.BigDecimal;
import java.time.Duration;

/** What the operator registers and the auction never changes. */
public record CadastroLote(int numero, String descricao, int quantidadeCabecas, BigDecimal lanceInicial,
                           BigDecimal incremento, Duration duracao) {
}
