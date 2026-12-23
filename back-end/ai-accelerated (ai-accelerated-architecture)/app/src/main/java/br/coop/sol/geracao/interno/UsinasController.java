package br.coop.sol.geracao.interno;

import br.coop.sol.geracao.FechamentoMensalDaUsina;
import br.coop.sol.geracao.MedicaoDaGeracao;
import br.coop.sol.geracao.Usina;
import br.coop.sol.geracao.Usinas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@Tag(name = "Geração")
@RestController
@RequestMapping("/api/usinas")
class UsinasController {

    private final Usinas usinas;
    private final MedicaoDaGeracao medicao;

    UsinasController(Usinas usinas, MedicaoDaGeracao medicao) {
        this.usinas = usinas;
        this.medicao = medicao;
    }

    record NovaUsina(@NotBlank @Size(max = 100) String nome,
                     @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal potenciaKwp,
                     @NotBlank @Size(max = 60) String distribuidora,
                     @NotNull LocalDate conexao,
                     @NotNull @DecimalMin("0.001") @DecimalMax("0.999") @Digits(integer = 0, fraction = 3)
                     BigDecimal fatorCapacidade) {
    }

    record Leitura(@NotNull LocalDate dia,
                   @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal injetadaKwh) {
    }

    @Operation(summary = "Cadastra uma usina (RF01)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Usina cadastrar(@Valid @RequestBody NovaUsina nova) {
        return usinas.cadastrar(nova.nome(), nova.potenciaKwp(), nova.distribuidora(), nova.conexao(),
                nova.fatorCapacidade());
    }

    @Operation(summary = "Lista as usinas")
    @GetMapping
    List<Usina> listar() {
        return usinas.todas();
    }

    @Operation(summary = "Registra a geração de um dia (UC04), enviada pelos inversores")
    @PostMapping("/{id}/geracao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void registrar(@PathVariable UUID id, @Valid @RequestBody Leitura leitura) {
        medicao.registrar(id, leitura.dia(), leitura.injetadaKwh());
    }

    @Operation(summary = "Fecha a geração do mês, quando todos os dias foram lidos")
    @PostMapping("/{id}/fechamentos/{mes}")
    FechamentoMensalDaUsina fechar(@PathVariable UUID id, @PathVariable YearMonth mes) {
        return medicao.fechar(id, mes);
    }
}
