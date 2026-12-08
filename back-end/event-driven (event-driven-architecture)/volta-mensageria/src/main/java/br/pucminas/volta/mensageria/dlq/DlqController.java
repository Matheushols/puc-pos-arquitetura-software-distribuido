package br.pucminas.volta.mensageria.dlq;

import br.pucminas.volta.eventos.Topico;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** RF13: events with errors and their resending, behind the administrator key of the entry API. */
@RestController
@RequestMapping("/api/v1/admin/dlq")
public class DlqController {

    private final AdministracaoDaDlq dlq;

    public DlqController(AdministracaoDaDlq dlq) {
        this.dlq = dlq;
    }

    @GetMapping("/{topico}")
    public List<EventoNaDlq> listar(@PathVariable String topico) {
        return dlq.listar(topico(topico));
    }

    @PostMapping("/{topico}/{eventoId}/reenviar")
    public ResponseEntity<EventoNaDlq> reenviar(@PathVariable String topico, @PathVariable UUID eventoId) {
        return dlq.reenviar(topico(topico), eventoId)
                .map(evento -> ResponseEntity.status(HttpStatus.ACCEPTED).body(evento))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Evento " + eventoId + " não está na DLQ de " + topico + "."));
    }

    private static Topico topico(String nome) {
        return Arrays.stream(Topico.values())
                .filter(topico -> topico.nome().equals(nome))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tópico desconhecido: " + nome));
    }
}
