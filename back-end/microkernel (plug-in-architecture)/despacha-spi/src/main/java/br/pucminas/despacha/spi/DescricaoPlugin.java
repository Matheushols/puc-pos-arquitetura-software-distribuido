package br.pucminas.despacha.spi;

import java.util.List;
import java.util.Objects;

/** What a plugin says about itself: identity, versions and the fields its configuration accepts. */
public record DescricaoPlugin(String id, String nome, String versao, String versaoContrato,
                              List<CampoConfiguracao> esquemaConfiguracao) {

    public DescricaoPlugin {
        exigirTexto(id, "id");
        exigirTexto(nome, "nome");
        exigirTexto(versao, "versao");
        exigirTexto(versaoContrato, "versaoContrato");
        esquemaConfiguracao = List.copyOf(Objects.requireNonNullElse(esquemaConfiguracao, List.of()));
    }

    private static void exigirTexto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("O campo " + campo + " da descrição do plugin é obrigatório.");
        }
    }
}
