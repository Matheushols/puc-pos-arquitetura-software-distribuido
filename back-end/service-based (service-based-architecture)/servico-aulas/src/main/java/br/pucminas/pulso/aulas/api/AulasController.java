package br.pucminas.pulso.aulas.api;

import br.pucminas.pulso.aulas.api.dto.AulaRequest;
import br.pucminas.pulso.aulas.api.dto.AulaResponse;
import br.pucminas.pulso.aulas.api.dto.CancelamentoResponse;
import br.pucminas.pulso.aulas.api.dto.ModalidadeRequest;
import br.pucminas.pulso.aulas.api.dto.ModalidadeResponse;
import br.pucminas.pulso.aulas.api.dto.ReservaRequest;
import br.pucminas.pulso.aulas.api.dto.ReservaResponse;
import br.pucminas.pulso.aulas.negocio.ServicoGrade;
import br.pucminas.pulso.aulas.negocio.ServicoReserva;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

/** RF05 to RF09. */
@RestController
@RequestMapping("/api/v1")
public class AulasController {

    private final ServicoGrade grade;
    private final ServicoReserva reservas;

    public AulasController(ServicoGrade grade, ServicoReserva reservas) {
        this.grade = grade;
        this.reservas = reservas;
    }

    @PostMapping("/modalidades")
    ResponseEntity<ModalidadeResponse> cadastrarModalidade(@Valid @RequestBody ModalidadeRequest pedido) {
        ModalidadeResponse modalidade = ModalidadeResponse.de(grade.cadastrarModalidade(pedido.nome(), pedido.duracaoMin()));
        return ResponseEntity.created(URI.create("/api/v1/modalidades/" + modalidade.id())).body(modalidade);
    }

    @GetMapping("/modalidades")
    List<ModalidadeResponse> listarModalidades() {
        return grade.listarModalidades().stream().map(ModalidadeResponse::de).toList();
    }

    @PostMapping("/aulas")
    ResponseEntity<AulaResponse> cadastrarAula(@Valid @RequestBody AulaRequest pedido) {
        Long id = grade.cadastrarAula(pedido.modalidadeId(), pedido.unidadeId(), pedido.professor(),
                pedido.inicio().toInstant(), pedido.capacidade()).getId();
        return ResponseEntity.created(URI.create("/api/v1/aulas/" + id)).body(AulaResponse.de(grade.buscar(id)));
    }

    @GetMapping("/aulas")
    List<AulaResponse> aulasDoDia(@RequestParam Long unidadeId,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return grade.aulasDoDia(unidadeId, data).stream().map(AulaResponse::de).toList();
    }

    @GetMapping("/aulas/{id}")
    AulaResponse buscarAula(@PathVariable Long id) {
        return AulaResponse.de(grade.buscar(id));
    }

    @PostMapping("/aulas/{id}/reservas")
    ResponseEntity<ReservaResponse> reservar(@PathVariable Long id, @Valid @RequestBody ReservaRequest pedido) {
        ReservaResponse reserva = ReservaResponse.de(reservas.reservar(id, pedido.alunoId()));
        return ResponseEntity.created(URI.create("/api/v1/reservas/" + reserva.id())).body(reserva);
    }

    @GetMapping("/reservas")
    List<ReservaResponse> reservasDoAluno(@RequestParam Long alunoId) {
        return reservas.doAluno(alunoId).stream().map(ReservaResponse::de).toList();
    }

    @GetMapping("/reservas/{id}")
    ReservaResponse buscarReserva(@PathVariable Long id) {
        return ReservaResponse.de(reservas.buscar(id));
    }

    @DeleteMapping("/reservas/{id}")
    CancelamentoResponse cancelar(@PathVariable Long id) {
        return CancelamentoResponse.de(reservas.cancelar(id));
    }

    @PostMapping("/reservas/{id}/presenca")
    ReservaResponse registrarPresenca(@PathVariable Long id) {
        return ReservaResponse.de(reservas.registrarPresenca(id));
    }
}
