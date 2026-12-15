package br.pucminas.chave.financeiro.api;

import br.pucminas.chave.financeiro.dominio.CobrancaId;
import br.pucminas.chave.financeiro.dominio.RepasseId;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

/** The identifiers of this module appear in Swagger as the UUID they become in JSON. */
@Configuration
class DocumentacaoDoFinanceiro {

    static {
        SpringDocUtils.getConfig()
                .replaceWithClass(CobrancaId.class, UUID.class)
                .replaceWithClass(RepasseId.class, UUID.class);
    }
}
