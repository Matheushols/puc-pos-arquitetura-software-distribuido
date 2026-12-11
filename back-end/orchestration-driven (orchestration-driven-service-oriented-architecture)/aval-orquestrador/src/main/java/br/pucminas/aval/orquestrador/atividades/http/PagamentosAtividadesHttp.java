package br.pucminas.aval.orquestrador.atividades.http;

import br.pucminas.aval.api.Cabecalhos;
import br.pucminas.aval.api.pagamentos.Deposito;
import br.pucminas.aval.api.pagamentos.NovaReserva;
import br.pucminas.aval.api.pagamentos.ReservaCriada;
import br.pucminas.aval.api.pagamentos.ResultadoPix;
import br.pucminas.aval.orquestrador.atividades.PagamentosAtividades;
import org.springframework.web.client.RestClient;

import java.util.UUID;

/** Idempotency keys derived from the request and the step (section 6.2). */
public class PagamentosAtividadesHttp implements PagamentosAtividades {

    private final RestClient http;

    public PagamentosAtividadesHttp(RestClient http) {
        this.http = http;
    }

    @Override
    public ReservaCriada reservarCaixa(NovaReserva reserva) {
        return Chamadas.executar("Reserva de caixa", () -> http.post().uri("/interno/v1/caixa/reservas")
                .header(Cabecalhos.IDEMPOTENCIA, reserva.pedidoId() + ":caixa")
                .body(reserva).retrieve().body(ReservaCriada.class));
    }

    @Override
    public void liberarCaixa(UUID pedidoId) {
        Chamadas.executar("Liberação do caixa", () -> http.post()
                .uri("/interno/v1/caixa/reservas/{pedido}/liberacao", pedidoId)
                .header(Cabecalhos.IDEMPOTENCIA, pedidoId + ":caixa:liberacao")
                .retrieve().toBodilessEntity());
    }

    @Override
    public ResultadoPix depositarPix(Deposito deposito, int tentativaDeChave) {
        return Chamadas.executar("Depósito PIX", () -> http.post().uri("/interno/v1/pix")
                .header(Cabecalhos.IDEMPOTENCIA, deposito.pedidoId() + ":pix:" + tentativaDeChave)
                .body(deposito).retrieve().body(ResultadoPix.class));
    }
}
