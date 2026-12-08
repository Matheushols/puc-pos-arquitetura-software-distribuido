package br.pucminas.pulso.matriculas.api;

import br.pucminas.pulso.matriculas.api.dto.CongelamentoRequest;
import br.pucminas.pulso.matriculas.api.dto.CongelamentoResponse;
import br.pucminas.pulso.matriculas.api.dto.MatriculaRequest;
import br.pucminas.pulso.matriculas.api.dto.MatriculaResponse;
import br.pucminas.pulso.matriculas.api.dto.SimulacaoCancelamentoResponse;
import br.pucminas.pulso.matriculas.dominio.Periodo;
import br.pucminas.pulso.matriculas.negocio.ServicoCongelamento;
import br.pucminas.pulso.matriculas.negocio.ServicoMatricula;
import br.pucminas.pulso.matriculas.negocio.erros.CongelamentoNaoPermitidoException;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/** RF02 to RF04: enrollment, freeze, cancellation and plan change. */
@RestController
@RequestMapping("/api/v1/matriculas")
public class MatriculaController {

    private final ServicoMatricula matriculas;
    private final ServicoCongelamento congelamentos;

    public MatriculaController(ServicoMatricula matriculas, ServicoCongelamento congelamentos) {
        this.matriculas = matriculas;
        this.congelamentos = congelamentos;
    }

    /** 201 even when Financeiro is down: the enrollment then answers AGUARDANDO_COBRANCA (section 16). */
    @PostMapping
    ResponseEntity<MatriculaResponse> matricular(@Valid @RequestBody MatriculaRequest pedido) {
        MatriculaResponse matricula = MatriculaResponse.de(
                matriculas.matricular(pedido.alunoId(), pedido.planoId(), pedido.unidadeBaseId()));
        return ResponseEntity.created(URI.create("/api/v1/matriculas/" + matricula.id())).body(matricula);
    }

    @GetMapping("/{id}")
    MatriculaResponse buscar(@PathVariable Long id) {
        return MatriculaResponse.de(matriculas.buscar(id));
    }

    @PostMapping("/{id}/congelamentos")
    ResponseEntity<CongelamentoResponse> congelar(@PathVariable Long id, @Valid @RequestBody CongelamentoRequest pedido) {
        if (pedido.fim().isBefore(pedido.inicio())) {
            throw new CongelamentoNaoPermitidoException("Congelamento não permitido: o fim é anterior ao início.");
        }
        CongelamentoResponse congelamento = CongelamentoResponse.de(
                congelamentos.congelar(id, new Periodo(pedido.inicio(), pedido.fim()), pedido.motivo()));
        return ResponseEntity.created(URI.create("/api/v1/matriculas/" + id + "/congelamentos/" + congelamento.id()))
                .body(congelamento);
    }

    @PostMapping("/{id}/descongelamento")
    MatriculaResponse descongelar(@PathVariable Long id) {
        return MatriculaResponse.de(congelamentos.descongelar(id));
    }

    @GetMapping("/{id}/simular-cancelamento")
    SimulacaoCancelamentoResponse simularCancelamento(@PathVariable Long id) {
        return SimulacaoCancelamentoResponse.de(id, matriculas.simularCancelamento(id));
    }

    @PostMapping("/{id}/cancelamento")
    MatriculaResponse cancelar(@PathVariable Long id) {
        return MatriculaResponse.de(matriculas.cancelar(id));
    }

    @PostMapping("/{id}/encerramento")
    MatriculaResponse encerrar(@PathVariable Long id) {
        return MatriculaResponse.de(matriculas.encerrar(id));
    }
}
