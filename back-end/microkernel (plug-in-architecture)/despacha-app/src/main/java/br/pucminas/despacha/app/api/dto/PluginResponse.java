package br.pucminas.despacha.app.api.dto;

import java.util.List;

public record PluginResponse(String id, String nome, String versao, String versaoContrato,
                             List<Campo> esquemaConfiguracao) {

    public record Campo(String nome, String descricao, boolean obrigatorio, boolean secreto) {
    }
}
