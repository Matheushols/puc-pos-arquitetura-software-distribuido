package br.pucminas.volta.notificacoes.dominio;

import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.cashback.CashbackEstornado;
import br.pucminas.volta.eventos.cashback.CashbackLiberado;
import br.pucminas.volta.eventos.cashback.CashbackPendenteCriado;
import br.pucminas.volta.eventos.cashback.CashbackRetido;
import br.pucminas.volta.eventos.carteira.SaqueFalhou;
import br.pucminas.volta.eventos.carteira.SaquePago;
import br.pucminas.volta.eventos.carteira.SaqueSolicitado;
import br.pucminas.volta.eventos.compras.CompraCancelada;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.eventos.engajamento.BonusIndicacaoConcedido;
import br.pucminas.volta.eventos.engajamento.Nivel;
import br.pucminas.volta.eventos.engajamento.NivelAlterado;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/**
 * RF12: the text the user reads for each relevant fact. Internal facts (evaluations, balance versions) produce no
 * message. Only withdrawal results are urgent (RN17).
 */
public final class Redacao {

    private static final Locale PT_BR = Locale.of("pt", "BR");

    private Redacao() {
    }

    public static List<Mensagem> mensagens(Evento evento) {
        return switch (evento) {
            case CompraRegistrada c -> List.of(normal(c.usuarioId(), "COMPRA_REGISTRADA",
                    "Recebemos sua compra de " + reais(c.valor()) + ". O cashback aparece em instantes."));
            case CompraCancelada c -> List.of(normal(c.usuarioId(), "COMPRA_CANCELADA",
                    "Sua compra foi cancelada pela loja."));
            case CashbackPendenteCriado c -> List.of(normal(c.usuarioId(), "CASHBACK_PENDENTE",
                    "Você tem " + reais(c.valor()) + " de cashback pendente, liberado quando a loja confirmar a compra."));
            case CashbackRetido c -> List.of(normal(c.usuarioId(), "CASHBACK_RETIDO",
                    "Seu cashback de " + reais(c.valor()) + " está em análise. Avisaremos quando terminar."));
            case CashbackLiberado c -> List.of(normal(c.usuarioId(), "CASHBACK_LIBERADO",
                    "Seu cashback de " + reais(c.valor()) + " foi liberado."));
            case CashbackEstornado c -> List.of(normal(c.usuarioId(), "CASHBACK_ESTORNADO",
                    "O cashback de " + reais(c.valor()) + " foi estornado."));
            case SaqueSolicitado s -> List.of(normal(s.usuarioId(), "SAQUE_SOLICITADO",
                    "Recebemos seu pedido de saque de " + reais(s.valor()) + "."));
            case SaquePago s -> List.of(urgente(s.usuarioId(), "SAQUE_PAGO",
                    "Seu saque de " + reais(s.valor()) + " foi pago por PIX."));
            case SaqueFalhou s -> List.of(urgente(s.usuarioId(), "SAQUE_FALHOU",
                    "Seu saque de " + reais(s.valor()) + " falhou e o valor voltou para o seu saldo."));
            case NivelAlterado n -> List.of(normal(n.usuarioId(), "NIVEL_ALTERADO", textoDoNivel(n)));
            case BonusIndicacaoConcedido b -> List.of(
                    normal(b.indicadorId(), "BONUS_INDICACAO",
                            "Bônus de indicação: " + reais(b.valorIndicador()) + ". Seu amigo fez a primeira compra!"),
                    normal(b.indicadoId(), "BONUS_INDICACAO", "Bônus de indicação: " + reais(b.valorIndicado())));
            default -> List.of();
        };
    }

    private static String textoDoNivel(NivelAlterado n) {
        return n.novo().compareTo(n.anterior()) > 0
                ? "Você subiu para " + nome(n.novo()) + "!"
                : "Seu nível agora é " + nome(n.novo()) + ".";
    }

    private static String nome(Nivel nivel) {
        return switch (nivel) {
            case BRONZE -> "Bronze";
            case PRATA -> "Prata";
            case OURO -> "Ouro";
        };
    }

    static String reais(BigDecimal valor) {
        return "R$ " + new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(PT_BR)).format(valor);
    }

    private static Mensagem normal(java.util.UUID usuario, String tipo, String texto) {
        return new Mensagem(usuario, tipo, texto, false);
    }

    private static Mensagem urgente(java.util.UUID usuario, String tipo, String texto) {
        return new Mensagem(usuario, tipo, texto, true);
    }
}
