package br.pucminas.balcao.lojas.separacao;

import java.text.Normalizer;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Separacao(UUID pedidoId, int lojaId, String codigoRetirada, String clienteNome, String autorizado,
                        boolean descontoPendente, boolean pagoNaRetirada, StatusSeparacao status, boolean prioritaria,
                        Instant recebidaEm, Instant prazo, Instant prontaEm, String traceparent, List<Item> itens) {

    private static final String LIVRE = "LIVRE";
    private static final String ANTIMICROBIANO = "ANTIMICROBIANO";

    /** Only the items still in the order. */
    public record Item(String sku, String nome, int quantidade, String classe) {

        public boolean exigeReceita() {
            return !LIVRE.equals(classe);
        }

        /** RN03: the prescription of an antimicrobial stays at the store. */
        public boolean retemReceita() {
            return ANTIMICROBIANO.equals(classe);
        }
    }

    /** RN10: the customer or the person named in the order, as written in the document. */
    public boolean podeSerRetiradaPor(String nomeNoDocumento) {
        String nome = semAcentos(nomeNoDocumento);
        return nome.equals(semAcentos(clienteNome)) || autorizado != null && nome.equals(semAcentos(autorizado));
    }

    private static String semAcentos(String nome) {
        return Normalizer.normalize(nome, Normalizer.Form.NFD).replaceAll("\\p{M}", "").strip().toLowerCase();
    }
}
