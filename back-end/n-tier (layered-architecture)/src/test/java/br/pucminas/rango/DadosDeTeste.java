package br.pucminas.rango;

import br.pucminas.rango.model.CategoriaRestaurante;
import br.pucminas.rango.model.Cliente;
import br.pucminas.rango.model.CondicoesEntrega;
import br.pucminas.rango.model.Cupom;
import br.pucminas.rango.model.Endereco;
import br.pucminas.rango.model.FormaPagamento;
import br.pucminas.rango.model.Horario;
import br.pucminas.rango.model.ItemCardapio;
import br.pucminas.rango.model.Localizacao;
import br.pucminas.rango.model.PagamentoPedido;
import br.pucminas.rango.model.Pedido;
import br.pucminas.rango.model.Restaurante;
import br.pucminas.rango.model.TipoCupom;
import br.pucminas.rango.model.ValoresPedido;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;

/** Builders for the sample data of the specification (section 18), shared by the tests. */
public final class DadosDeTeste {

    public static final Instant AGORA = Instant.parse("2026-12-03T02:30:00Z"); // 23:30 in Belo Horizonte

    private DadosDeTeste() {
    }

    public static Restaurante brasaBurger() {
        return new Restaurante("Brasa Burger", "11222333000181", CategoriaRestaurante.LANCHES,
                localizacao("-19.9385", "-43.9343"),
                new CondicoesEntrega(dinheiro("7.00"), dinheiro("25.00"), dinheiro("5.00"), dinheiro("1.20")),
                new Horario(LocalTime.of(18, 0), LocalTime.of(2, 0)));
    }

    public static Restaurante sushiKaze() {
        return new Restaurante("Sushi Kaze", "22333444000172", CategoriaRestaurante.JAPONESA,
                localizacao("-19.9330", "-43.9300"),
                new CondicoesEntrega(dinheiro("5.00"), dinheiro("60.00"), dinheiro("6.90"), dinheiro("1.50")),
                new Horario(LocalTime.of(11, 30), LocalTime.of(23, 0)));
    }

    public static Restaurante cantinaPampulha() {
        return new Restaurante("Cantina Pampulha", "33444555000163", CategoriaRestaurante.ITALIANA,
                localizacao("-19.8580", "-43.9680"),
                new CondicoesEntrega(dinheiro("10.00"), dinheiro("40.00"), dinheiro("4.00"), dinheiro("1.20")),
                new Horario(LocalTime.of(11, 0), LocalTime.of(15, 0)));
    }

    public static ItemCardapio smashDuplo(Restaurante restaurante) {
        return new ItemCardapio(restaurante, "Smash Duplo", "Dois blends de 90 g", "Burgers", dinheiro("34.90"));
    }

    public static ItemCardapio batataRustica(Restaurante restaurante) {
        return new ItemCardapio(restaurante, "Batata Rústica", null, "Acompanhamentos", dinheiro("16.50"));
    }

    public static Cliente ana() {
        return new Cliente("Ana Souza", "ana@exemplo.com", "31999990000");
    }

    public static Endereco puc(Cliente cliente) {
        return new Endereco(cliente, "PUC", "Av. Dom José Gaspar", "500", "Coração Eucarístico",
                "Belo Horizonte", "30535901", localizacao("-19.9228", "-43.9925"));
    }

    public static Cupom bemVindo10() {
        return new Cupom("BEMVINDO10", TipoCupom.PERCENTUAL, dinheiro("10.00"), dinheiro("15.00"),
                dinheiro("30.00"), Instant.parse("2027-12-31T23:59:59Z"), 1000);
    }

    public static Cupom freteGratis() {
        return new Cupom("FRETEGRATIS", TipoCupom.FRETE_GRATIS, null, null, dinheiro("50.00"),
                Instant.parse("2027-06-30T23:59:59Z"), 500);
    }

    public static Endereco pracaSete(Cliente cliente) {
        return new Endereco(cliente, "Centro", "Praça Sete de Setembro", "s/n", "Centro",
                "Belo Horizonte", "30130000", localizacao("-19.9191", "-43.9386"));
    }

    public static Pedido pedidoSemItens(Cliente cliente, Restaurante restaurante) {
        return pedidoSemItens(cliente, restaurante, AGORA);
    }

    public static Pedido pedidoSemItens(Cliente cliente, Restaurante restaurante, Instant criadoEm) {
        ValoresPedido valores = new ValoresPedido(dinheiro("86.30"), dinheiro("10.20"), dinheiro("8.63"), dinheiro("87.87"));
        return new Pedido(cliente, restaurante, "Av. Dom José Gaspar, 500 - Coração Eucarístico, Belo Horizonte",
                dinheiro("6.33"), valores, "BEMVINDO10", new PagamentoPedido(FormaPagamento.PIX, null), criadoEm);
    }

    public static <T> T comId(T entidade, long id) {
        ReflectionTestUtils.setField(entidade, "id", id);
        return entidade;
    }

    public static BigDecimal dinheiro(String valor) {
        return new BigDecimal(valor);
    }

    private static Localizacao localizacao(String latitude, String longitude) {
        return new Localizacao(new BigDecimal(latitude), new BigDecimal(longitude));
    }
}
