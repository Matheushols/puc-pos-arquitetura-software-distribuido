package br.pucminas.volta.compras.aplicacao;

import br.pucminas.volta.compras.dominio.Compra;
import br.pucminas.volta.compras.dominio.StatusCompra;

import java.util.UUID;

/** @param efeito false when the notice repeated one already applied (RN01, RN02): accepted, nothing changed */
public record ResultadoDoAviso(UUID compraId, StatusCompra status, boolean efeito) {

    static ResultadoDoAviso aplicado(Compra compra) {
        return new ResultadoDoAviso(compra.id(), compra.status(), true);
    }

    static ResultadoDoAviso semEfeito(Compra compra) {
        return new ResultadoDoAviso(compra.id(), compra.status(), false);
    }
}
