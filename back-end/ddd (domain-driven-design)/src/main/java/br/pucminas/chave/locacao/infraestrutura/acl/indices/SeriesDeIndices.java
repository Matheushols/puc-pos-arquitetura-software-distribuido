package br.pucminas.chave.locacao.infraestrutura.acl.indices;

import br.pucminas.chave.locacao.dominio.contrato.IndiceReajuste;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/** Which public series feeds each index, and how it is published. Only the anticorruption layer knows this. */
@ConfigurationProperties("chave")
record SeriesDeIndices(Map<IndiceReajuste, Serie> seriesDeIndices, Integracoes integracoes) {

    enum Tipo {
        /** The series already brings the 12-month accumulated value of each month. */
        ACUMULADO_12_MESES,
        /** The series brings the monthly variation; the 12 months are compounded here. */
        MENSAL
    }

    record Serie(int codigo, Tipo tipo) {
    }

    record Integracoes(String indicesUrl) {
    }
}
