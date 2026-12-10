package br.pucminas.plateia.unidade.api;

import br.pucminas.plateia.unidade.fila.RespostaFila;
import br.pucminas.plateia.unidade.fila.ServicoFila;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** RF02 and RF03: entering the waiting room and asking for the position. */
@RestController
@Tag(name = "2. Sala de espera", description = "RF02 e RF03")
public class FilaController {

    private final ServicoFila fila;

    public FilaController(ServicoFila fila) {
        this.fila = fila;
    }

    public record PedidoEntrada(@NotBlank String cpf, String dispositivo) {
    }

    @Operation(summary = "Entra na sala de espera", description = "Uma posição por CPF e por dispositivo (RN05). Antes da abertura, fica na ANTESSALA.")
    @PostMapping("/api/v1/shows/{showId}/fila")
    @ResponseStatus(HttpStatus.CREATED)
    RespostaFila entrar(@PathVariable String showId, @Valid @RequestBody PedidoEntrada pedido) {
        return fila.entrar(showId, pedido.cpf(), pedido.dispositivo());
    }

    @Operation(summary = "Posição, estimativa e aviso de esgotamento", description = "Quando ADMITIDO, devolve o tokenAdmissao: cole-o no Authorize (admissao).")
    @GetMapping("/api/v1/fila/{token}")
    RespostaFila consultar(@PathVariable String token) {
        return fila.consultar(token);
    }
}
