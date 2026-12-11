package br.pucminas.aval.orquestrador.atividades.http;

import br.pucminas.aval.api.simulador.ParametrosOferta;
import br.pucminas.aval.api.simulador.Simulacao;
import br.pucminas.aval.orquestrador.atividades.SimuladorAtividades;
import org.springframework.web.client.RestClient;

public class SimuladorAtividadesHttp implements SimuladorAtividades {

    private final RestClient http;

    public SimuladorAtividadesHttp(RestClient http) {
        this.http = http;
    }

    @Override
    public Simulacao calcularOferta(ParametrosOferta parametros) {
        return Chamadas.executar("Cálculo da oferta", () -> http.post().uri("/interno/v1/ofertas").body(parametros)
                .retrieve().body(Simulacao.class));
    }
}
