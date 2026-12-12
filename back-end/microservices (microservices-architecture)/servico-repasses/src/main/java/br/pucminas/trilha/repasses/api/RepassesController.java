package br.pucminas.trilha.repasses.api;

import br.pucminas.trilha.plataforma.erros.AcessoNegadoException;
import br.pucminas.trilha.plataforma.seguranca.Usuario;
import br.pucminas.trilha.repasses.aplicacao.Fechamento;
import br.pucminas.trilha.repasses.dominio.Competencia;
import br.pucminas.trilha.repasses.dominio.StatusLancamento;
import br.pucminas.trilha.repasses.persistencia.Livro;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@Tag(name = "Repasses")
public class RepassesController {

    private final Livro livro;
    private final Fechamento fechamento;

    public RepassesController(Livro livro, Fechamento fechamento) {
        this.livro = livro;
        this.fechamento = fechamento;
    }

    /** T21: an instructor sees only their own statement; the admin may ask for anyone's. */
    @GetMapping("/api/v1/repasses/{competencia}")
    @Operation(summary = "Extrato do instrutor no mês (AAAA-MM)")
    public Extrato extrato(@AuthenticationPrincipal Jwt token, @PathVariable String competencia,
                           @RequestParam(required = false) String instrutorId) {
        Usuario usuario = Usuario.de(token);
        String de = instrutorId == null ? usuario.id() : instrutorId;
        if (!de.equals(usuario.id()) && !usuario.admin()) {
            throw new AcessoNegadoException("Um instrutor só vê o próprio repasse.");
        }
        String mes = Competencia.validar(competencia);
        List<Livro.Lancamento> lancamentos = livro.extrato(de, mes);
        BigDecimal aReceber = lancamentos.stream()
                .filter(l -> l.status() == StatusLancamento.CONFIRMADO || l.status() == StatusLancamento.PAGO)
                .map(Livro.Lancamento::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal provisorio = lancamentos.stream().filter(l -> l.status() == StatusLancamento.PROVISORIO)
                .map(Livro.Lancamento::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Extrato(de, mes, livro.jaFechado(mes), aReceber, provisorio, lancamentos);
    }

    @PostMapping("/api/v1/repasses/{competencia}/fechamento")
    @Operation(summary = "Fecha o mês (o agendamento faz isso no dia 5; admin)")
    public Livro.Fechamento fechar(@PathVariable String competencia) {
        return fechamento.fechar(Competencia.validar(competencia));
    }

    public record Extrato(String instrutorId, String competencia, boolean fechado, BigDecimal total,
                          BigDecimal provisorio, List<Livro.Lancamento> lancamentos) {
    }
}
