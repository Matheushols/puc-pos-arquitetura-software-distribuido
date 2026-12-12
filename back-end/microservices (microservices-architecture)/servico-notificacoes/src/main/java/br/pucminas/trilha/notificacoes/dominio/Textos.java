package br.pucminas.trilha.notificacoes.dominio;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/** The texts of the e-mails of RF14, in Portuguese, without any infrastructure: tested as plain functions. */
public final class Textos {

    private static final Locale BRASIL = Locale.of("pt", "BR");

    private Textos() {
    }

    public static Mensagem assinaturaCobrada(Destinatario d, BigDecimal valor) {
        return new Mensagem(d.email(), "Pagamento da assinatura confirmado",
                "Olá, " + d.nome() + ".\n\nRecebemos " + reais(valor) + " da sua assinatura Trilha. "
                        + "Bons estudos!");
    }

    public static Mensagem vendaConfirmada(Destinatario d, String cursoId, BigDecimal valor) {
        return new Mensagem(d.email(), "Compra confirmada",
                "Olá, " + d.nome() + ".\n\nSua compra do curso " + cursoId + " (" + reais(valor)
                        + ") foi confirmada. O acesso é vitalício e você tem 7 dias para pedir reembolso.");
    }

    public static Mensagem pagamentoFalhou(Destinatario d, int tentativa, String motivo) {
        String quando = tentativa > 0 ? " (nova tentativa " + tentativa + " de 3)" : "";
        return new Mensagem(d.email(), "Não conseguimos cobrar seu cartão",
                "Olá, " + d.nome() + ".\n\nO pagamento foi recusado" + quando + ": " + motivo + ".\n"
                        + "Atualize o cartão para não perder o acesso.");
    }

    public static Mensagem assinaturaSuspensa(Destinatario d, String motivo) {
        String porque = "INADIMPLENCIA".equals(motivo)
                ? "as três novas tentativas de cobrança foram recusadas"
                : "o período pago depois do cancelamento terminou";
        return new Mensagem(d.email(), "Sua assinatura foi suspensa",
                "Olá, " + d.nome() + ".\n\nSua assinatura foi suspensa porque " + porque + ". "
                        + "Seu progresso fica guardado e volta quando você reativar.");
    }

    public static Mensagem reembolsado(Destinatario d, BigDecimal valor) {
        return new Mensagem(d.email(), "Reembolso realizado",
                "Olá, " + d.nome() + ".\n\nDevolvemos " + reais(valor) + " ao seu meio de pagamento.");
    }

    public static Mensagem cursoConcluido(Destinatario d, String tituloCurso) {
        return new Mensagem(d.email(), "Você concluiu " + tituloCurso + "!",
                "Parabéns, " + d.nome() + "!\n\nVocê concluiu todas as aulas de " + tituloCurso + ". "
                        + "Seu certificado está sendo emitido.");
    }

    public static Mensagem certificadoEmitido(Destinatario d, String tituloCurso, String codigo, String urlPublica) {
        return new Mensagem(d.email(), "Parabéns, seu certificado está pronto",
                "Olá, " + d.nome() + ".\n\nSeu certificado de " + tituloCurso + " foi emitido com o código "
                        + codigo + ".\nQualquer pessoa pode verificá-lo em " + urlPublica
                        + "/api/v1/certificados/verificar/" + codigo);
    }

    public static Mensagem certificadoRevogado(Destinatario d, String codigo) {
        return new Mensagem(d.email(), "Certificado revogado",
                "Olá, " + d.nome() + ".\n\nO certificado " + codigo
                        + " foi revogado porque o curso foi reembolsado.");
    }

    public static Mensagem repasseFechado(Destinatario d, String competencia, BigDecimal total) {
        return new Mensagem(d.email(), "Repasse de " + competencia + " fechado",
                "Olá, " + d.nome() + ".\n\nO seu repasse de " + competencia + " foi fechado em " + reais(total)
                        + ". O extrato está em /api/v1/repasses/" + competencia + ".");
    }

    static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(BRASIL).format(valor).replace(' ', ' ');
    }
}
