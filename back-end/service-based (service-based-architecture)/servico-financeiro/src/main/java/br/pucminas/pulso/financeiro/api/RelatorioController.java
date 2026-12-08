package br.pucminas.pulso.financeiro.api;

import br.pucminas.pulso.financeiro.dominio.InadimplenteFrequente;
import br.pucminas.pulso.financeiro.negocio.ServicoRelatorio;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
public class RelatorioController {

    private final ServicoRelatorio relatorios;

    public RelatorioController(ServicoRelatorio relatorios) {
        this.relatorios = relatorios;
    }

    @GetMapping("/api/v1/relatorios/inadimplentes-frequentes")
    List<InadimplenteFrequente> inadimplentesFrequentes(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return relatorios.inadimplentesFrequentes(de, ate);
    }
}
