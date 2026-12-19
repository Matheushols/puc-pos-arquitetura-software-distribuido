package br.pucminas.martelo.api;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.pucminas.martelo.aplicacao.ConsultaDoPregao;
import br.pucminas.martelo.aplicacao.ConsultaDoPregao.LoteComResultado;
import br.pucminas.martelo.aplicacao.EncerrarLote;
import br.pucminas.martelo.aplicacao.GestaoDeLeiloes;
import br.pucminas.martelo.aplicacao.LanceRegistrado;
import br.pucminas.martelo.dominio.Arremate;
import br.pucminas.martelo.dominio.CadastroLote;
import br.pucminas.martelo.dominio.EventoLote;
import br.pucminas.martelo.dominio.Leilao;
import br.pucminas.martelo.dominio.Lote;
import br.pucminas.martelo.dominio.StatusLeilao;
import br.pucminas.martelo.dominio.StatusLote;
import br.pucminas.martelo.dominio.TipoEvento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Registration of auctions and lots, the results (RF12) and the history of a lot. */
@RestController
@RequestMapping("/api/leiloes")
class LeilaoController {

    private static final BigDecimal COMISSAO_PADRAO = new BigDecimal("5.00");
    private static final int DURACAO_PADRAO_S = 120;

    private final GestaoDeLeiloes gestao;
    private final ConsultaDoPregao consulta;
    private final EncerrarLote encerrarLote;

    LeilaoController(GestaoDeLeiloes gestao, ConsultaDoPregao consulta, EncerrarLote encerrarLote) {
        this.gestao = gestao;
        this.consulta = consulta;
        this.encerrarLote = encerrarLote;
    }

    record NovoLeilao(@NotBlank @Size(max = 120) String nome, @NotNull Instant inicio,
                      @PositiveOrZero @DecimalMax("100") @Digits(integer = 3, fraction = 2)
                      BigDecimal comissaoPercentual) {
    }

    record NovoLote(@Positive int numero, @NotBlank @Size(max = 200) String descricao,
                    @Positive @Max(100_000) int quantidadeCabecas,
                    @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal lanceInicial,
                    @NotNull @Positive @Digits(integer = 7, fraction = 2) BigDecimal incremento,
                    @Min(10) @Max(3600) Integer duracaoS) {

        CadastroLote cadastro() {
            return new CadastroLote(numero, descricao, quantidadeCabecas, lanceInicial.setScale(2),
                    incremento.setScale(2), Duration.ofSeconds(duracaoS == null ? DURACAO_PADRAO_S : duracaoS));
        }
    }

    record ResumoLeilao(String codigo, String nome, Instant inicio, BigDecimal comissaoPercentual,
                        StatusLeilao status) {

        static ResumoLeilao de(Leilao leilao) {
            return new ResumoLeilao(leilao.codigo(), leilao.nome(), leilao.inicio(), leilao.comissaoPercentual(),
                    leilao.status());
        }
    }

    /** Public: the buyer by first name and city, and no commission. */
    record ResumoLote(int numero, String descricao, int quantidadeCabecas, BigDecimal lanceInicial,
                      BigDecimal incremento, StatusLote status, long seq, BigDecimal valor, String lider,
                      BigDecimal totalLote, Instant fimPrevisto) {

        static ResumoLote de(LoteComResultado item) {
            Lote lote = item.lote();
            var estado = lote.estado();
            return new ResumoLote(lote.cadastro().numero(), lote.cadastro().descricao(),
                    lote.cadastro().quantidadeCabecas(), lote.cadastro().lanceInicial(), lote.cadastro().incremento(),
                    estado.status(), estado.sequencia(), estado.valorAtual(),
                    estado.lider() == null ? null : estado.lider().apelido(),
                    item.arremate() == null ? null : item.arremate().totalLote(), estado.fimPrevisto());
        }
    }

    record LeilaoCompleto(ResumoLeilao leilao, List<ResumoLote> lotes) {
    }

    record ArremateDoPainel(int lote, String vencedor, BigDecimal valorPorCabeca, BigDecimal totalLote,
                            BigDecimal comissao, BigDecimal totalComprador) {

        static ArremateDoPainel de(LoteComResultado item) {
            Arremate arremate = item.arremate();
            return new ArremateDoPainel(item.lote().cadastro().numero(), item.lote().estado().lider().apelido(),
                    arremate.valorPorCabeca(), arremate.totalLote(), arremate.comissao(), arremate.totalComprador());
        }
    }

    record EventoDoHistorico(long seq, TipoEvento tipo, Object dados) {

        static EventoDoHistorico de(EventoLote evento) {
            return new EventoDoHistorico(evento.sequencia(), evento.tipo(), evento.dados());
        }
    }

    @GetMapping
    List<ResumoLeilao> listar() {
        return consulta.leiloes().stream().map(ResumoLeilao::de).toList();
    }

    @GetMapping("/{codigo}")
    LeilaoCompleto detalhar(@PathVariable String codigo) {
        return new LeilaoCompleto(ResumoLeilao.de(consulta.leilao(codigo)),
                consulta.lotes(codigo).stream().map(ResumoLote::de).toList());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ResumoLeilao criar(@Valid @RequestBody NovoLeilao novo) {
        BigDecimal comissao = novo.comissaoPercentual() == null ? COMISSAO_PADRAO : novo.comissaoPercentual();
        return ResumoLeilao.de(gestao.criar(novo.nome(), novo.inicio(), comissao));
    }

    @PostMapping("/{codigo}/encerramento")
    ResumoLeilao encerrar(@PathVariable String codigo) {
        return ResumoLeilao.de(gestao.encerrar(codigo));
    }

    @PostMapping("/{codigo}/lotes")
    @ResponseStatus(HttpStatus.CREATED)
    ResumoLote incluirLote(@PathVariable String codigo, @Valid @RequestBody NovoLote novo) {
        return ResumoLote.de(new LoteComResultado(gestao.incluirLote(codigo, novo.cadastro()), null));
    }

    /** RN11: a lot without bids goes back to the queue. */
    @PostMapping("/{codigo}/lotes/{numero}/repasse")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void repassar(@PathVariable String codigo, @PathVariable int numero) {
        encerrarLote.repassar(codigo, numero);
    }

    @GetMapping("/{codigo}/lotes/{numero}/eventos")
    List<EventoDoHistorico> eventos(@PathVariable String codigo, @PathVariable int numero,
                                    @RequestParam(defaultValue = "0") long depoisDe) {
        return consulta.eventos(codigo, numero, depoisDe).stream().map(EventoDoHistorico::de).toList();
    }

    /** The evidence of RN13: every bid, with the refused ones and the reason. */
    @GetMapping("/{codigo}/lotes/{numero}/lances")
    List<LanceRegistrado> lances(@PathVariable String codigo, @PathVariable int numero) {
        return consulta.lances(codigo, numero);
    }

    @GetMapping("/{codigo}/arremates")
    List<ArremateDoPainel> arremates(@PathVariable String codigo) {
        return consulta.lotes(codigo).stream().filter(item -> item.arremate() != null)
                .map(ArremateDoPainel::de).toList();
    }
}
