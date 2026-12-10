package br.pucminas.plateia.unidade.api;

import br.pucminas.plateia.modelo.EstadoReserva;
import br.pucminas.plateia.modelo.Ingresso;
import br.pucminas.plateia.modelo.Reserva;
import br.pucminas.plateia.modelo.TipoIngresso;
import br.pucminas.plateia.unidade.pagamento.RespostaPagamento;
import br.pucminas.plateia.unidade.pagamento.ServicoPagamento;
import br.pucminas.plateia.unidade.reserva.PedidoReserva;
import br.pucminas.plateia.unidade.reserva.ServicoReserva;
import jakarta.validation.Valid;
import br.pucminas.plateia.unidade.config.ConfiguracaoDocumentacao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** RF05 to RF08. The view never shows the CPF hash nor the encrypted CPF. */
@RestController
@Tag(name = "4. Reservas e ingressos", description = "RF05 a RF08")
public class ReservaController {

    private final ServicoReserva reservas;
    private final ServicoPagamento pagamentos;
    private final Clock relogio;

    public ReservaController(ServicoReserva reservas, ServicoPagamento pagamentos, Clock relogio) {
        this.reservas = reservas;
        this.pagamentos = pagamentos;
        this.relogio = relogio;
    }

    public record VisaoReserva(String reservaId, String showId, String setorId, List<VisaoItem> itens,
                               BigDecimal subtotal, BigDecimal taxa, BigDecimal total, EstadoReserva estado,
                               Instant expiraEm, long segundosRestantes, List<String> ingressos) {
    }

    public record VisaoItem(String lugarId, TipoIngresso tipo, BigDecimal preco) {
    }

    public record VisaoIngresso(String codigo, String setorId, String lugarId, TipoIngresso tipo, String qr,
                                boolean utilizado) {
    }

    @Operation(summary = "Reserva de 1 a 4 ingressos de um setor", description = "Pista: itens sem lugarId. Repetir a Idempotency-Key devolve a mesma reserva (200).", security = @SecurityRequirement(name = ConfiguracaoDocumentacao.ADMISSAO))
    @PostMapping("/api/v1/reservas")
    ResponseEntity<VisaoReserva> reservar(
            @RequestHeader(value = Cabecalhos.IDEMPOTENCIA, required = false) String chave,
            @Parameter(hidden = true) @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String autorizacao,
            @RequestHeader(value = Cabecalhos.DISPOSITIVO, required = false) String dispositivo,
            @Valid @RequestBody PedidoReserva pedido) {
        ServicoReserva.Resultado resultado = reservas.reservar(pedido, chave, Cabecalhos.bearer(autorizacao),
                dispositivo);
        return ResponseEntity.status(resultado.criada() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(visao(resultado.reserva()));
    }

    @Operation(summary = "Detalhe e tempo restante")
    @GetMapping("/api/v1/reservas/{id}")
    VisaoReserva detalhar(@PathVariable String id) {
        return visao(reservas.buscar(id));
    }

    @Operation(summary = "Inicia o pagamento (simulado)", description = "Devolve o idPagamento; a confirmação chega pelo webhook.")
    @PostMapping("/api/v1/reservas/{id}/pagamento")
    @ResponseStatus(HttpStatus.ACCEPTED)
    RespostaPagamento pagar(@PathVariable String id) {
        return pagamentos.iniciar(id);
    }

    @Operation(summary = "Ingressos com QR")
    @GetMapping("/api/v1/reservas/{id}/ingressos")
    List<VisaoIngresso> ingressos(@PathVariable String id) {
        return pagamentos.ingressos(id).stream().map(ReservaController::visao).toList();
    }

    private VisaoReserva visao(Reserva reserva) {
        long restantes = reserva.ativa()
                ? Math.max(0, Duration.between(relogio.instant(), reserva.expiraEm()).toSeconds())
                : 0;
        List<VisaoItem> itens = reserva.itens().stream()
                .map(item -> new VisaoItem(item.lugarId(), item.tipo(), item.preco()))
                .toList();
        return new VisaoReserva(reserva.reservaId(), reserva.showId(), reserva.setorId(), itens, reserva.subtotal(),
                reserva.taxa(), reserva.total(), reserva.estado(), reserva.expiraEm(), restantes,
                reserva.ingressos());
    }

    private static VisaoIngresso visao(Ingresso ingresso) {
        return new VisaoIngresso(ingresso.codigo(), ingresso.setorId(), ingresso.lugarId(), ingresso.tipo(),
                ingresso.qrAssinado(), ingresso.utilizado());
    }
}
