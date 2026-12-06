package br.pucminas.despacha.plugins.rotapostal;

import br.pucminas.despacha.spi.Local;

import java.util.Set;

/** How far the destination is from the origin, as Rota Postal sees it (section 10.1). */
enum Regiao {
    LOCAL(3),
    REGIONAL(5),
    NACIONAL(8);

    private final int prazoBaseDiasUteis;

    Regiao(int prazoBaseDiasUteis) {
        this.prazoBaseDiasUteis = prazoBaseDiasUteis;
    }

    static Regiao entre(Local origem, Local destino, Set<String> ufsVizinhas) {
        if (destino.mesmaUf(origem)) {
            return LOCAL;
        }
        return ufsVizinhas.contains(destino.uf()) ? REGIONAL : NACIONAL;
    }

    int prazoBaseDiasUteis() {
        return prazoBaseDiasUteis;
    }
}
