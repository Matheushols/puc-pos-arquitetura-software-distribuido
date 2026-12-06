package br.pucminas.lastro.api.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** {"ids": [3, 1, 2]}: the rule 3 gets priority 1, the rule 1 priority 2, and so on. */
public record OrdemRegrasRequest(@NotEmpty List<@NotNull Long> ids) {
}
