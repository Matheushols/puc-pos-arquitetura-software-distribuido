package br.pucminas.aval.orquestrador.atividades.http;

import br.pucminas.aval.api.credito.AberturaAnalise;
import br.pucminas.aval.api.credito.AnaliseAberta;
import br.pucminas.aval.api.credito.AvaliacaoFraude;
import br.pucminas.aval.api.credito.ConsultaBiro;
import br.pucminas.aval.api.credito.DecisaoPolitica;
import br.pucminas.aval.api.credito.EntradaPolitica;
import br.pucminas.aval.api.credito.ResultadoBiro;
import br.pucminas.aval.api.credito.ResultadoFraude;
import br.pucminas.aval.orquestrador.atividades.CreditoAtividades;
import org.springframework.web.client.RestClient;

import java.util.UUID;

public class CreditoAtividadesHttp implements CreditoAtividades {

    private final RestClient http;

    public CreditoAtividadesHttp(RestClient http) {
        this.http = http;
    }

    @Override
    public ResultadoBiro consultarBiro(ConsultaBiro consulta) {
        return Chamadas.executar("Consulta ao birô", () -> http.post().uri("/interno/v1/biro/consultas").body(consulta)
                .retrieve().body(ResultadoBiro.class));
    }

    @Override
    public ResultadoFraude avaliarFraude(AvaliacaoFraude avaliacao) {
        return Chamadas.executar("Antifraude", () -> http.post().uri("/interno/v1/fraude/avaliacoes").body(avaliacao)
                .retrieve().body(ResultadoFraude.class));
    }

    @Override
    public DecisaoPolitica aplicarPolitica(EntradaPolitica entrada) {
        return Chamadas.executar("Política de crédito", () -> http.post().uri("/interno/v1/politica/avaliacoes")
                .body(entrada).retrieve().body(DecisaoPolitica.class));
    }

    @Override
    public AnaliseAberta abrirAnaliseManual(AberturaAnalise abertura) {
        return Chamadas.executar("Abertura da análise manual", () -> http.post().uri("/interno/v1/analises")
                .body(abertura).retrieve().body(AnaliseAberta.class));
    }

    @Override
    public void expirarAnaliseManual(UUID pedidoId) {
        Chamadas.executar("Expiração da análise manual", () -> http.post()
                .uri("/interno/v1/analises/{pedido}/expiracao", pedidoId).retrieve().toBodilessEntity());
    }
}
