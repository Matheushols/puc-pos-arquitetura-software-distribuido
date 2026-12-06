package br.pucminas.despacha.spi;

import java.math.BigDecimal;

/** An option as the plugin offers it. The core validates it (RN12) before showing it to anyone. */
public record OpcaoOferecida(String servico, Modalidade modalidade, BigDecimal preco, int prazoDiasUteis) {
}
