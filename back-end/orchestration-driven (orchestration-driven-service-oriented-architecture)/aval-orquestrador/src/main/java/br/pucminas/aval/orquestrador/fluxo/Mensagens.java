package br.pucminas.aval.orquestrador.fluxo;

import br.pucminas.aval.api.simulador.Oferta;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Texts sent to the customer (RF11). Amounts and dates only; never the CPF or the key. */
final class Mensagens {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM 'às' HH'h'mm").withZone(FUSO);
    private static final Locale BRASIL = Locale.forLanguageTag("pt-BR");

    private Mensagens() {
    }

    static String recebido() {
        return "Recebemos o seu pedido. Ele está em análise.";
    }

    static String emAnaliseManual() {
        return "O seu pedido está com um analista. A resposta sai em até 24 horas.";
    }

    static String ofertaDisponivel(Oferta oferta) {
        return "Sua oferta está disponível: " + oferta.parcelas() + " parcelas de " + reais(oferta.valorParcela())
                + ", " + reais(oferta.valorLiberado()) + " na sua conta. Válida até " + DATA_HORA.format(oferta.validaAte()) + ".";
    }

    static String assineOContrato(Instant ate) {
        return "Seu contrato está pronto. Assine até " + DATA_HORA.format(ate) + ".";
    }

    static String atualizeAChavePix(Instant ate) {
        return "Não conseguimos depositar. Informe outra chave PIX até " + DATA_HORA.format(ate) + ".";
    }

    static String dinheiroNaConta(BigDecimal valor) {
        return "O dinheiro está na sua conta: " + reais(valor) + ".";
    }

    static String canceladoSemCobranca() {
        return "Seu pedido foi cancelado. Nenhum valor foi liberado ou será cobrado.";
    }

    static String recusado() {
        return "Não foi possível aprovar o seu pedido agora.";
    }

    static String encerrado(String motivo) {
        return "Seu pedido foi encerrado: " + motivo + ".";
    }

    private static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(BRASIL).format(valor).replace(' ', ' ');
    }
}
