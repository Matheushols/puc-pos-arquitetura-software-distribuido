package br.pucminas.despacha.spi;

/**
 * One configuration field of a plugin. A secret field (a carrier token, for instance) is stored
 * encrypted by the core and never comes back in API responses.
 */
public record CampoConfiguracao(String nome, String descricao, boolean obrigatorio, boolean secreto) {

    public static CampoConfiguracao obrigatorio(String nome, String descricao) {
        return new CampoConfiguracao(nome, descricao, true, false);
    }

    public static CampoConfiguracao opcional(String nome, String descricao) {
        return new CampoConfiguracao(nome, descricao, false, false);
    }
}
