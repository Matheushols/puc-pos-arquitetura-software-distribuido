package br.pucminas.chave.vistorias.api;

import br.pucminas.chave.vistorias.dominio.ReparoId;
import br.pucminas.chave.vistorias.dominio.VistoriaId;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

/** The identifiers of this module appear in Swagger as the UUID they become in JSON. */
@Configuration
class DocumentacaoDasVistorias {

    static {
        SpringDocUtils.getConfig()
                .replaceWithClass(ReparoId.class, UUID.class)
                .replaceWithClass(VistoriaId.class, UUID.class);
    }
}
