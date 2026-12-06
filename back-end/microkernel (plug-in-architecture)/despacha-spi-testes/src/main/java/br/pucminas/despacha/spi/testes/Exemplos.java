package br.pucminas.despacha.spi.testes;

import br.pucminas.despacha.spi.Local;
import br.pucminas.despacha.spi.Pacote;
import br.pucminas.despacha.spi.PedidoCotacao;

import java.math.BigDecimal;

/** Places and packages of section 15, so every plugin test speaks about the same scenario. */
public final class Exemplos {

    public static final Local BELO_HORIZONTE = local("30130000", "MG", "Belo Horizonte", true, "-19.9167", "-43.9345");
    public static final Local MONTES_CLAROS = local("39400001", "MG", "Montes Claros", false, "-16.7282", "-43.8578");
    public static final Local SALVADOR = local("40140110", "BA", "Salvador", true, "-12.9714", "-38.5014");
    public static final Local SAO_PAULO = local("01310100", "SP", "São Paulo", true, "-23.5505", "-46.6333");
    public static final Local PORTO_ALEGRE = local("90010000", "RS", "Porto Alegre", true, "-30.0346", "-51.2177");

    /** Section 15.2: 30 x 20 x 15 cm, 1.80 kg, chargeable 2.00 kg. */
    public static final Pacote KIT_PRESENTES = pacote(30, 20, 15, "1.80", "2.00");
    /** Section 15.3: 40 x 30 x 30 cm, 2.00 kg, chargeable 6.00 kg. */
    public static final Pacote CAIXA_GRANDE = pacote(40, 30, 30, "2.00", "6.00");

    private Exemplos() {
    }

    public static Local local(String cep, String uf, String cidade, boolean capital, String latitude, String longitude) {
        return new Local(cep, uf, cidade, capital, new BigDecimal(latitude), new BigDecimal(longitude));
    }

    public static Pacote pacote(int comprimento, int largura, int altura, String pesoReal, String pesoTaxado) {
        return new Pacote(comprimento, largura, altura, new BigDecimal(pesoReal), new BigDecimal(pesoTaxado));
    }

    public static PedidoCotacao deBeloHorizonte(Local destino, Pacote pacote) {
        return new PedidoCotacao(BELO_HORIZONTE, destino, pacote, new BigDecimal("249.90"));
    }
}
