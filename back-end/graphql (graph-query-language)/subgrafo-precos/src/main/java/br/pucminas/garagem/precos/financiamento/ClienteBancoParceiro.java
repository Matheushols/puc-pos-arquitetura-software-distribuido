package br.pucminas.garagem.precos.financiamento;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import br.pucminas.garagem.plataforma.erros.ErroDeOperacao;
import br.pucminas.garagem.precos.PropriedadesPrecos;
import br.pucminas.garagem.precos.clientes.ClienteHttp;

/** Interest rate of the partner bank for a term. */
@Component
public class ClienteBancoParceiro {

    private static final Logger LOG = LoggerFactory.getLogger(ClienteBancoParceiro.class);

    private final RestClient http;

    ClienteBancoParceiro(RestClient.Builder construtor, PropriedadesPrecos propriedades) {
        this.http = ClienteHttp.criar(construtor, propriedades.banco().url(), propriedades.banco().prazo());
    }

    record Taxa(BigDecimal taxaMensal) {
    }

    public BigDecimal taxaMensal(int parcelas) {
        try {
            return http.get().uri("/v1/taxas?parcelas={parcelas}", parcelas).retrieve().body(Taxa.class)
                    .taxaMensal();
        } catch (RestClientException e) {
            LOG.warn("banco parceiro sem resposta: {}", e.getMessage());
            throw new ErroDeOperacao("SERVICO_EXTERNO_INDISPONIVEL", "Simulação indisponível no momento");
        }
    }
}
