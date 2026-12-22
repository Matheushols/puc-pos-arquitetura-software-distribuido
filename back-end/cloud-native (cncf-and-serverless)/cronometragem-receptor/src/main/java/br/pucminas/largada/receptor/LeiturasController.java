package br.pucminas.largada.receptor;

import io.swagger.v3.oas.annotations.tags.Tag;
import br.pucminas.largada.plataforma.erros.Problema;
import br.pucminas.largada.plataforma.eventos.EventoNaoPublicadoException;
import br.pucminas.largada.plataforma.eventos.Eventos;
import br.pucminas.largada.plataforma.seguranca.Canal;
import br.pucminas.largada.plataforma.seguranca.ExigeCanal;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * RF06. The answer comes only after JetStream stored every reading of the batch, so a 202 means nothing is lost
 * even if the processor is at zero replicas (section 18.4). A mat that gets an error sends the batch again.
 */
@Tag(name = "Cronometragem", description = "Leituras dos tapetes enviadas pelo cronometrista.")
@RestController
class LeiturasController {

    /** Must match the processor: it reads batches of 200 and keeps four of them in flight. */
    static final int EM_VOO = 800;

    private final Eventos eventos;
    private final Clock relogio;
    private final Counter recebidas;

    LeiturasController(Eventos eventos, Clock relogio, MeterRegistry metricas) {
        this.eventos = eventos;
        this.relogio = relogio;
        this.recebidas = metricas.counter("largada.leituras.recebidas");
        // KEDA reads the backlog of this consumer, so it exists before the first processor ever starts.
        eventos.garantirConsumidor(Eventos.FLUXO_LEITURAS, "processador", "leituras.>", EM_VOO);
    }

    record LoteDoTapete(@NotNull UUID provaId, @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,20}") String ponto,
                        @NotBlank @Size(max = 40) String tapeteId,
                        @NotEmpty @Size(max = 1000) List<@Valid LeituraDoChip> leituras) {
    }

    record LeituraDoChip(@NotBlank @Size(max = 30) String chip, @NotNull Instant instante) {
    }

    record Aceitas(int aceitas) {
    }

    @PostMapping("/api/cronometragem/leituras")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @ExigeCanal(Canal.CRONOMETRISTA)
    Aceitas receber(@Valid @RequestBody LoteDoTapete lote) {
        Instant agora = relogio.instant();
        List<Eventos.Envio> envios = lote.leituras().stream().map(l -> {
            Leitura leitura = new Leitura(lote.provaId(), l.chip(), lote.ponto(), l.instante(), lote.tapeteId(), agora);
            return new Eventos.Envio(leitura.assunto(), leitura.id(), leitura);
        }).toList();
        try {
            eventos.publicarTodos(envios);
        } catch (EventoNaoPublicadoException erro) {
            throw new Problema(HttpStatus.SERVICE_UNAVAILABLE, "leituras-nao-guardadas",
                    "As leituras não foram guardadas; envie o lote de novo.").com("retryAfter", 1);
        }
        recebidas.increment(envios.size());
        return new Aceitas(envios.size());
    }
}
