package br.pucminas.aval.orquestrador.atividades.http;

import br.pucminas.aval.api.clientes.ClienteCadastrado;
import br.pucminas.aval.api.clientes.DadosCliente;
import br.pucminas.aval.api.clientes.ResultadoIdentidade;
import br.pucminas.aval.orquestrador.atividades.ClientesAtividades;
import org.springframework.web.client.RestClient;

import java.util.UUID;

public class ClientesAtividadesHttp implements ClientesAtividades {

    private final RestClient http;

    public ClientesAtividadesHttp(RestClient http) {
        this.http = http;
    }

    @Override
    public ClienteCadastrado cadastrar(DadosCliente dados) {
        return Chamadas.executar("Cadastro do cliente", () -> http.post().uri("/interno/v1/clientes").body(dados)
                .retrieve().body(ClienteCadastrado.class));
    }

    @Override
    public ResultadoIdentidade verificarIdentidade(UUID clienteId) {
        return Chamadas.executar("Verificação de identidade", () -> http.post()
                .uri("/interno/v1/clientes/{id}/verificacoes", clienteId).retrieve().body(ResultadoIdentidade.class));
    }
}
