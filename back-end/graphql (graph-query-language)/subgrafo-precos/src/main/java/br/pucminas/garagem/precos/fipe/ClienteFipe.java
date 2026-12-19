package br.pucminas.garagem.precos.fipe;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import br.pucminas.garagem.precos.PropriedadesPrecos;
import br.pucminas.garagem.precos.clientes.ClienteHttp;

/** The external table answers one model per call, so the missing ones are asked at the same time. */
@Component
class ClienteFipe {

    private static final Logger LOG = LoggerFactory.getLogger(ClienteFipe.class);

    private final RestClient http;

    ClienteFipe(RestClient.Builder construtor, PropriedadesPrecos propriedades) {
        this.http = ClienteHttp.criar(construtor, propriedades.fipe().url(), propriedades.fipe().prazo());
    }

    Map<ModeloFipe, ConsultaFipe> valores(Collection<ModeloFipe> modelos) {
        Map<ModeloFipe, ConsultaFipe> respostas = new ConcurrentHashMap<>();
        try (ExecutorService tarefas = Executors.newVirtualThreadPerTaskExecutor()) {
            modelos.forEach(modelo -> tarefas.submit(() -> respostas.put(modelo, consultar(modelo))));
        }
        return respostas;
    }

    private ConsultaFipe consultar(ModeloFipe modelo) {
        try {
            ValorFipe valor = http.get().uri("/v1/referencias/{codigo}/{ano}", modelo.codigo(), modelo.ano())
                    .retrieve().body(ValorFipe.class);
            return new ConsultaFipe.Respondida(Optional.ofNullable(valor));
        } catch (HttpClientErrorException.NotFound e) {
            return new ConsultaFipe.Respondida(Optional.empty());
        } catch (RestClientException e) {
            LOG.warn("FIPE: sem resposta para {} ({})", modelo, e.getMessage());
            return new ConsultaFipe.Falhou();
        }
    }
}
