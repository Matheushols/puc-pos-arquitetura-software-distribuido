package br.pucminas.garagem.anuncios.persistencia;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import br.pucminas.garagem.anuncios.dominio.FiltroAnuncios;

/** Turns the filter into fixed SQL fragments with bound values. No text from the client enters the SQL. */
final class CriteriosDeBusca {

    private final List<String> condicoes = new ArrayList<>(List.of("status = 'ATIVO'"));
    private final Map<String, Object> parametros = new HashMap<>();

    private CriteriosDeBusca() {
    }

    static CriteriosDeBusca de(FiltroAnuncios filtro) {
        CriteriosDeBusca criterios = new CriteriosDeBusca();
        criterios.quando(filtro.cidade(), "cidade = :cidade", "cidade");
        criterios.quando(filtro.marca(), "lower(marca) = lower(:marca)", "marca");
        criterios.quando(filtro.modelo(), "lower(modelo) = lower(:modelo)", "modelo");
        criterios.quando(filtro.precoMaximo(), "preco <= :precoMaximo", "precoMaximo");
        criterios.quando(filtro.anoMinimo(), "ano >= :anoMinimo", "anoMinimo");
        criterios.quando(filtro.quilometragemMaxima(), "quilometragem <= :kmMaxima", "kmMaxima");
        criterios.quando(filtro.cambio() == null ? null : filtro.cambio().name(), "cambio = :cambio", "cambio");
        return criterios;
    }

    String sql() {
        return String.join(" AND ", condicoes);
    }

    Map<String, Object> parametros() {
        return parametros;
    }

    private void quando(Object valor, String condicao, String parametro) {
        if (valor != null) {
            condicoes.add(condicao);
            parametros.put(parametro, valor);
        }
    }
}
