package br.pucminas.chave.financeiro.api;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import br.pucminas.chave.financeiro.aplicacao.ConsultasFinanceiras;
import br.pucminas.chave.financeiro.dominio.AcertoCaucao;
import br.pucminas.chave.financeiro.dominio.Cobranca;
import br.pucminas.chave.financeiro.dominio.CobrancaId;
import br.pucminas.chave.financeiro.dominio.ContaCaucao;
import br.pucminas.chave.financeiro.dominio.Debito;
import br.pucminas.chave.financeiro.dominio.Repasse;
import br.pucminas.chave.financeiro.dominio.RepasseId;
import br.pucminas.chave.plataforma.seguranca.UsuarioAtual;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Section 17, context Financeiro. */
@RestController
class FinanceiroController {

    private final ConsultasFinanceiras consultas;
    private final UsuarioAtual usuario;
    private final Clock relogio;

    FinanceiroController(ConsultasFinanceiras consultas, UsuarioAtual usuario, Clock relogio) {
        this.consultas = consultas;
        this.usuario = usuario;
        this.relogio = relogio;
    }

    record CobrancaResposta(CobrancaId id, String competencia, String tipo, String descricao, Dinheiro valor,
                            LocalDate vencimento, String status, LocalDate quitadaEm, Dinheiro valorPago,
                            Dinheiro multa, Dinheiro juros) {

        static CobrancaResposta de(Cobranca c) {
            return new CobrancaResposta(c.id(), c.competencia().toString(), c.tipo().name(), c.descricao(), c.valor(),
                    c.vencimento(), c.status().name(), c.quitadaEm(), c.valorPago(),
                    c.encargos() == null ? null : c.encargos().multa(),
                    c.encargos() == null ? null : c.encargos().juros());
        }
    }

    record ValorDevido(CobrancaId id, LocalDate em, Dinheiro valor, Dinheiro multa, Dinheiro juros, Dinheiro total) {
    }

    record RepasseResposta(RepasseId id, CobrancaId cobrancaId, ContratoId contratoId, Dinheiro bruto, Dinheiro taxa,
                           Dinheiro liquido, LocalDate previsto, String status) {

        static RepasseResposta de(Repasse r) {
            return new RepasseResposta(r.id(), r.cobrancaId(), r.contratoId(), r.bruto(), r.taxa(), r.liquido(),
                    r.previsto(), r.status().name());
        }
    }

    record AcertoResposta(Dinheiro depositado, Dinheiro rendimentos, List<Debito> debitos, Dinheiro totalDebitos,
                          Dinheiro devolvido, Dinheiro cobrado, LocalDate data) {

        static AcertoResposta de(AcertoCaucao a) {
            return new AcertoResposta(a.depositado(), a.rendimentos(), a.debitos(), a.totalDebitos(), a.aDevolver(),
                    a.aCobrar(), a.data());
        }
    }

    record ContaCaucaoResposta(ContratoId contratoId, Dinheiro depositado, Dinheiro rendimentos,
                               AcertoResposta acerto) {

        static ContaCaucaoResposta de(ContaCaucao c) {
            return new ContaCaucaoResposta(c.contratoId(), c.depositado(), c.rendimentos(),
                    c.acerto().map(AcertoResposta::de).orElse(null));
        }
    }

    @GetMapping("/api/v1/contratos/{id}/cobrancas")
    List<CobrancaResposta> cobrancas(@PathVariable UUID id) {
        return consultas.cobrancasDoContrato(new ContratoId(id), usuario.pessoaId()).stream()
                .map(CobrancaResposta::de).toList();
    }

    /** What the provider must collect to pay this charge on a given day (RN-F03). */
    @GetMapping("/api/v1/cobrancas/{id}/valor-devido")
    ValorDevido valorDevido(@PathVariable UUID id, @RequestParam(required = false) LocalDate em) {
        Cobranca cobranca = consultas.cobranca(new CobrancaId(id), usuario.pessoaId());
        LocalDate data = em == null ? LocalDate.now(relogio) : em;
        var encargos = cobranca.encargosEm(data);
        return new ValorDevido(cobranca.id(), data, cobranca.valor(), encargos.multa(), encargos.juros(),
                cobranca.totalDevidoEm(data));
    }

    @GetMapping("/api/v1/proprietarios/{id}/repasses")
    List<RepasseResposta> repasses(@PathVariable UUID id) {
        return consultas.repassesDoProprietario(new PessoaId(id), usuario.pessoaId()).stream()
                .map(RepasseResposta::de).toList();
    }

    @GetMapping("/api/v1/contratos/{id}/caucao")
    ContaCaucaoResposta caucao(@PathVariable UUID id) {
        return ContaCaucaoResposta.de(consultas.contaDaCaucao(new ContratoId(id), usuario.pessoaId()));
    }
}
