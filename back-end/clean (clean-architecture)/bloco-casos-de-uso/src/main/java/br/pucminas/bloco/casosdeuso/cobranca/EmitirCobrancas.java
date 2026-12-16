package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.comum.Transacao;
import br.pucminas.bloco.casosdeuso.portas.AvisoDeCobranca;
import br.pucminas.bloco.casosdeuso.portas.BoletoRegistrado;
import br.pucminas.bloco.casosdeuso.portas.GeradorBoletos;
import br.pucminas.bloco.casosdeuso.portas.Notificador;
import br.pucminas.bloco.casosdeuso.portas.Relogio;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCobrancas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioRateios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;
import br.pucminas.bloco.entidades.CalendarioBancario;
import br.pucminas.bloco.entidades.Cobranca;
import br.pucminas.bloco.entidades.CobrancaId;
import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.Cota;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.ItemAdicional;
import br.pucminas.bloco.entidades.Rateio;
import br.pucminas.bloco.entidades.Unidade;
import br.pucminas.bloco.entidades.UnidadeId;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * RF04: one charge per quota of a closed month, with the items waiting for the unit (RN13), registered with the
 * boleto provider. The residents are told after the commit.
 */
public final class EmitirCobrancas {

    private final RepositorioCondominios condominios;
    private final RepositorioUnidades unidades;
    private final RepositorioRateios rateios;
    private final RepositorioCobrancas cobrancas;
    private final GeradorBoletos geradorBoletos;
    private final Notificador notificador;
    private final Relogio relogio;
    private final UnidadeDeTrabalho transacao;

    public EmitirCobrancas(RepositorioCondominios condominios, RepositorioUnidades unidades,
                           RepositorioRateios rateios, RepositorioCobrancas cobrancas,
                           GeradorBoletos geradorBoletos, Notificador notificador, Relogio relogio,
                           UnidadeDeTrabalho transacao) {
        this.condominios = condominios;
        this.unidades = unidades;
        this.rateios = rateios;
        this.cobrancas = cobrancas;
        this.geradorBoletos = geradorBoletos;
        this.notificador = notificador;
        this.relogio = relogio;
        this.transacao = transacao;
    }

    public void executar(PedidoEmissao pedido, SaidaEmissao saida) {
        if (!pedido.solicitante().gere(pedido.condominio())) {
            saida.acessoNegado();
            return;
        }
        Transacao.executarEApresentar(transacao, () -> emitir(pedido, saida));
    }

    private Runnable emitir(PedidoEmissao pedido, SaidaEmissao saida) {
        if (!condominios.bloquear(pedido.condominio())) {
            return () -> saida.naoEncontrado("condomínio " + pedido.condominio());
        }
        Rateio rateio = rateios.buscar(pedido.condominio(), pedido.competencia()).orElse(null);
        if (rateio == null) {
            return () -> saida.competenciaNaoFechada(pedido.competencia());
        }
        if (rateios.cobrado(pedido.condominio(), pedido.competencia())) {
            return () -> saida.cobrancasJaEmitidas(pedido.competencia());
        }
        Condominio condominio = condominios.porId(pedido.condominio()).orElseThrow();
        // LinkedHashMap keeps the order of the units (101, 102, ... 1202): the boletos come out in that order.
        Map<UnidadeId, Unidade> porId = unidades.doCondominio(pedido.condominio()).stream()
                .collect(Collectors.toMap(Unidade::id, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        Map<UnidadeId, Cota> cotas = rateio.cotas().stream()
                .collect(Collectors.toMap(Cota::unidade, Function.identity()));
        LocalDate vencimento = pedido.competencia().vencimento(condominio.diaDeVencimento(),
                CalendarioBancario.nacional());                                                    // RN06

        List<Cobranca> emitidas = new ArrayList<>();
        for (UnidadeId unidade : porId.keySet()) {
            Cota cota = cotas.get(unidade);
            if (cota != null) emitidas.add(emitirUma(cota, rateio, vencimento));
        }
        rateios.marcarCobrado(pedido.condominio(), pedido.competencia(), relogio.agora());

        RespostaEmissao resposta = new RespostaEmissao(condominio.nome(), pedido.competencia(), vencimento,
                Dinheiro.somar(emitidas.stream().map(Cobranca::total)),
                emitidas.stream().map(c -> linha(c, porId.get(c.unidade()))).toList());
        return () -> {
            emitidas.forEach(c -> notificador.cobrancaEmitida(c.unidade(), aviso(condominio, porId, c)));
            saida.apresentar(resposta);
        };
    }

    private Cobranca emitirUma(Cota cota, Rateio rateio, LocalDate vencimento) {
        List<ItemAdicional> pendentes = cobrancas.itensPendentes(cota.unidade());                  // RN13
        Cobranca cobranca = Cobranca.emitir(CobrancaId.novo(), cota, rateio.competencia(), pendentes, vencimento);
        BoletoRegistrado boleto = geradorBoletos.registrar(cobranca);
        cobranca.registrarBoleto(boleto.nossoNumero(), boleto.linhaDigitavel());
        cobrancas.salvar(cobranca);
        return cobranca;
    }

    private static LinhaCobranca linha(Cobranca cobranca, Unidade unidade) {
        return new LinhaCobranca(unidade.identificacao(), cobranca.id(), cobranca.principal(),
                cobranca.total().menos(cobranca.principal()), cobranca.total(), cobranca.nossoNumero(),
                cobranca.linhaDigitavel());
    }

    private static AvisoDeCobranca aviso(Condominio condominio, Map<UnidadeId, Unidade> unidades, Cobranca cobranca) {
        return new AvisoDeCobranca(condominio.nome(), unidades.get(cobranca.unidade()).identificacao(),
                cobranca.competencia(), cobranca.total(), cobranca.vencimento(), cobranca.linhaDigitavel());
    }
}
