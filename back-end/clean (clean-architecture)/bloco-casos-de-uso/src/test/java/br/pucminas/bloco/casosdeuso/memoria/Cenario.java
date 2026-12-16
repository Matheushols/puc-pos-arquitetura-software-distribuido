package br.pucminas.bloco.casosdeuso.memoria;

import br.pucminas.bloco.casosdeuso.cadastro.CadastrarUnidades;
import br.pucminas.bloco.casosdeuso.cobranca.ConsultarCobrancasDaUnidade;
import br.pucminas.bloco.casosdeuso.cobranca.ConsultarInadimplencia;
import br.pucminas.bloco.casosdeuso.cobranca.EmitirCobrancas;
import br.pucminas.bloco.casosdeuso.cobranca.RegistrarPagamento;
import br.pucminas.bloco.casosdeuso.comum.Papel;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.contas.GerarPrestacaoDeContas;
import br.pucminas.bloco.casosdeuso.despesas.LancarDespesa;
import br.pucminas.bloco.casosdeuso.fechamento.FecharMesERatear;
import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;
import br.pucminas.bloco.casosdeuso.reserva.CancelarReserva;
import br.pucminas.bloco.casosdeuso.reserva.ReservarAreaComum;
import br.pucminas.bloco.entidades.Categoria;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Despesa;
import br.pucminas.bloco.entidades.DespesaId;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.FracaoIdeal;
import br.pucminas.bloco.entidades.Unidade;
import br.pucminas.bloco.entidades.UnidadeId;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The Ipê Amarelo building of section 15, in memory: 24 units (101 to 504 at 1/28, penthouses 1101, 1102, 1201
 * and 1202 at 2/28) and the expenses of December 2026, with the clock on 01/01/2027 at 06:00.
 */
public class Cenario {

    public static final CondominioId IPE = new CondominioId("ipe");
    public static final Competencia DEZEMBRO = Competencia.de("2026-12");
    public static final Solicitante SINDICO = new Solicitante("sindico", Papel.SINDICO, IPE, null);
    public static final Solicitante ADMINISTRADORA = new Solicitante("administradora", Papel.ADMINISTRADORA, null,
            null);

    public final RepositorioCondominiosEmMemoria condominios = new RepositorioCondominiosEmMemoria();
    public final RepositorioUnidadesEmMemoria unidades = new RepositorioUnidadesEmMemoria(unidadesDoIpe());
    public final RepositorioDespesasEmMemoria despesas = new RepositorioDespesasEmMemoria(despesasDeDezembro());
    public final RepositorioRateiosEmMemoria rateios = new RepositorioRateiosEmMemoria();
    public final RepositorioCobrancasEmMemoria cobrancas = new RepositorioCobrancasEmMemoria(unidades);
    public final RepositorioReservasEmMemoria reservas = new RepositorioReservasEmMemoria();
    public final RelogioFalso relogio = new RelogioFalso("2027-01-01T06:00");
    public final GeradorBoletosFalso geradorBoletos = new GeradorBoletosFalso();
    public final NotificadorFalso notificador = new NotificadorFalso();
    public final UnidadeDeTrabalho transacao = UnidadeDeTrabalho.direta();

    public Cenario() {
        condominios.salvar(Condominio.comRegrasPadrao(IPE, "Edifício Ipê Amarelo", "Belo Horizonte"));
    }

    public static Solicitante morador(String unidade) {
        return new Solicitante("morador" + unidade, Papel.CONDOMINO, IPE, unidade);
    }

    public Unidade unidade(String identificacao) {
        return unidades.porIdentificacao(identificacao);
    }

    public FecharMesERatear fecharMesERatear() {
        return new FecharMesERatear(condominios, unidades, despesas, rateios, relogio, transacao);
    }

    public CadastrarUnidades cadastrarUnidades() {
        return new CadastrarUnidades(condominios, unidades, transacao);
    }

    public LancarDespesa lancarDespesa() {
        return new LancarDespesa(condominios, despesas, rateios, transacao);
    }

    public EmitirCobrancas emitirCobrancas() {
        return new EmitirCobrancas(condominios, unidades, rateios, cobrancas, geradorBoletos, notificador, relogio,
                transacao);
    }

    public RegistrarPagamento registrarPagamento() {
        return new RegistrarPagamento(cobrancas, unidades, condominios, transacao);
    }

    public ConsultarInadimplencia consultarInadimplencia() {
        return new ConsultarInadimplencia(condominios, unidades, cobrancas, relogio);
    }

    public ConsultarCobrancasDaUnidade consultarCobrancasDaUnidade() {
        return new ConsultarCobrancasDaUnidade(unidades, condominios, cobrancas, relogio);
    }

    public ReservarAreaComum reservarAreaComum() {
        return new ReservarAreaComum(unidades, reservas, cobrancas, relogio, transacao);
    }

    public CancelarReserva cancelarReserva() {
        return new CancelarReserva(reservas, unidades, cobrancas, relogio, transacao);
    }

    public GerarPrestacaoDeContas gerarPrestacaoDeContas() {
        return new GerarPrestacaoDeContas(condominios, despesas, rateios, cobrancas, relogio);
    }

    public static List<Unidade> unidadesDoIpe() {
        List<Unidade> unidades = new ArrayList<>();
        for (int andar = 1; andar <= 5; andar++) {
            for (int finalDaUnidade = 1; finalDaUnidade <= 4; finalDaUnidade++) {
                unidades.add(unidade(String.valueOf(andar * 100 + finalDaUnidade), "1/28"));
            }
        }
        for (String cobertura : List.of("1101", "1102", "1201", "1202")) {
            unidades.add(unidade(cobertura, "2/28"));
        }
        return unidades;
    }

    /** Section 15.2: R$ 18.600,00. */
    public static List<Despesa> despesasDeDezembro() {
        return Map.of(
                        Categoria.AGUA_ESGOTO, "3850.00",
                        Categoria.ENERGIA, "1420.00",
                        Categoria.PORTARIA, "8900.00",
                        Categoria.LIMPEZA, "2600.00",
                        Categoria.MANUTENCAO, "980.00",
                        Categoria.SEGURO, "450.00",
                        Categoria.ADMINISTRACAO, "400.00")
                .entrySet().stream()
                .map(e -> new Despesa(DespesaId.novo(), IPE, DEZEMBRO, e.getKey(), null, Dinheiro.de(e.getValue())))
                .toList();
    }

    private static Unidade unidade(String identificacao, String fracao) {
        return new Unidade(UnidadeId.novo(), IPE, identificacao, FracaoIdeal.de(fracao));
    }
}
