package br.pucminas.chave.locacao.api;

import br.pucminas.chave.locacao.dominio.proposta.PropostaId;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

/** The identifiers of this module appear in Swagger as the UUID they become in JSON. */
@Configuration
class DocumentacaoDaLocacao {

    static {
        SpringDocUtils.getConfig()
                .replaceWithClass(PropostaId.class, UUID.class);
    }
}
