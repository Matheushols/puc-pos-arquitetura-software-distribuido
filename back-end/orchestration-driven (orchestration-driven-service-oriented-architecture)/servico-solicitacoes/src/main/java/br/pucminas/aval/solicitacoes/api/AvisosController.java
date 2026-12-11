package br.pucminas.aval.solicitacoes.api;

import br.pucminas.aval.api.avisos.Aviso;
import br.pucminas.aval.solicitacoes.aplicacao.Solicitacoes;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Internal: Crédito (analyst's decision) and Contratos (signature) report here. */
@Hidden
@RestController
public class AvisosController {

    private final Solicitacoes solicitacoes;

    public AvisosController(Solicitacoes solicitacoes) {
        this.solicitacoes = solicitacoes;
    }

    @PostMapping("/interno/v1/avisos")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void receber(@RequestBody Aviso aviso) {
        solicitacoes.receberAviso(aviso);
    }
}
