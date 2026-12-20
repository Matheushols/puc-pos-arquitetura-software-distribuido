package br.pucminas.balcao.estoque;

import br.pucminas.balcao.estoque.comandos.Reserva;
import br.pucminas.balcao.estoque.comandos.Reservas;
import br.pucminas.balcao.estoque.consulta.AtrasoDoCdc;
import br.pucminas.balcao.estoque.consulta.DiretorioDeLojas;
import br.pucminas.balcao.estoque.eventos.EventoInvalidoException;
import br.pucminas.balcao.estoque.eventos.OuvintesDaSaga;
import br.pucminas.balcao.estoque.legado.OuvintesDoLegado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.GenericContainer;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class EstoqueIT extends Infra {

    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.4-alpine").withExposedPorts(6379);
    private static final AtomicLong POSICAO = new AtomicLong(1_000);
    private static final AtomicLong PRODUTO = new AtomicLong(1);
    private static final int ALDEOTA = 12;
    private static final int MEIRELES = 14;

    @Autowired
    OuvintesDaSaga saga;
    @Autowired
    OuvintesDoLegado legado;
    @Autowired
    Reservas reservas;
    @Autowired
    DiretorioDeLojas lojas;
    @Autowired
    AtrasoDoCdc atraso;
    @Autowired
    StringRedisTemplate redis;

    private String sku;

    @DynamicPropertySource
    static void redis(DynamicPropertyRegistry registro) {
        REDIS.start();
        registro.add("spring.data.redis.host", REDIS::getHost);
        registro.add("spring.data.redis.port", REDIS::getFirstMappedPort);
        registro.add("balcao.monolito-url", () -> "http://localhost:1");
        registro.add("balcao.lojas-url", () -> "http://localhost:1");
    }

    @BeforeEach
    void umProdutoNovo() {
        lojas.gravar(List.of(new DiretorioDeLojas.Loja(ALDEOTA, "Aldeota", -3.739074, -38.491349),
                new DiretorioDeLojas.Loja(13, "Varjota", -3.727757, -38.485610),
                new DiretorioDeLojas.Loja(MEIRELES, "Meireles", -3.717910, -38.485779),
                new DiretorioDeLojas.Loja(16, "Messejana", -3.843479, -38.483220)));
        sku = "%013d".formatted(PRODUTO.getAndIncrement());
        legado.produto(mudanca("{\"cd_ean\":\"%s\",\"fl_fracionado\":\"N\",\"qt_por_caixa\":1}".formatted(sku)));
        atraso.batimento(Instant.now());
    }

    @Test
    void mostraAsLojasDoRaioComOQuePodeVender() throws Exception {
        estoque(ALDEOTA, 7, 0);
        estoque(13, 1, 0);
        estoque(MEIRELES, 4, 0);
        estoque(16, 40, 0);
        criarPedido(UUID.randomUUID(), 1);

        consultar().andExpect(jsonPath("$.lojas[*].lojaId", contains(ALDEOTA, MEIRELES)))
                .andExpect(jsonPath("$.lojas[*].distanciaKm", contains(1.2, 2.8)))
                .andExpect(jsonPath("$.lojas[*].disponivel", contains(5, 3)));
        http.perform(get("/api/disponibilidade/" + sku).param("lojaId", "14"))
                .andExpect(jsonPath("$.lojas[0].distanciaKm").value(0.0));
    }

    @Test
    void apagarORedisNaoPerdeNada() throws Exception {
        estoque(ALDEOTA, 7, 0);
        consultar().andExpect(jsonPath("$.lojas[0].disponivel").value(6));
        redis.execute((RedisCallback<Object>) conexao -> {
            conexao.serverCommands().flushAll();
            return null;
        });
        criarPedido(UUID.randomUUID(), 2);
        consultar().andExpect(jsonPath("$.lojas[0].disponivel").value(4));
    }

    @Test
    void semEstoqueNadaEReservado() {
        estoque(ALDEOTA, 3, 0);
        UUID pedido = UUID.randomUUID();
        criarPedido(pedido, 3);
        assertThat(publicados(pedido)).containsExactly("EstoqueIndisponivel");
        assertThat(saldo("reservado_app")).isZero();
    }

    @Test
    void t13PagamentoRecusadoLiberaAReserva() {
        estoque(ALDEOTA, 7, 0);
        UUID pedido = UUID.randomUUID();
        criarPedido(pedido, 2);
        assertThat(saldo("reservado_app")).isEqualTo(2);
        saga.receber(evento("PagamentoRecusado", pedido, "{}"));
        assertThat(saldo("reservado_app")).isZero();
        assertThat(status(pedido)).isEqualTo("LIBERADA");
    }

    @Test
    void t15PedidoExpiradoLiberaAReserva() {
        estoque(ALDEOTA, 7, 0);
        UUID pedido = UUID.randomUUID();
        criarPedido(pedido, 1);
        saga.receber(evento("PedidoProntoParaRetirada", pedido, "{\"prontoEm\":\"2027-03-15T13:31:00Z\"}"));
        assertThat(jdbc.queryForObject("SELECT valida_ate = '2027-03-18T13:31:00Z' FROM reserva WHERE pedido_id = ?",
                Boolean.class, pedido)).isTrue();
        saga.receber(evento("PedidoExpirado", pedido, "{}"));
        assertThat(saldo("reservado_app")).isZero();
    }

    @Test
    void t16MesmoEventoDuasVezesReservaUmaVez() {
        estoque(ALDEOTA, 7, 0);
        String mensagem = evento("PedidoCriado", UUID.randomUUID(), pedidoCom(1));
        saga.receber(mensagem);
        saga.receber(mensagem);
        assertThat(saldo("reservado_app")).isEqualTo(1);
    }

    @Test
    void t17VendaNoCaixaEReservaNoMesmoSegundo() throws Exception {
        estoque(ALDEOTA, 7, 0);
        criarPedido(UUID.randomUUID(), 1);
        criarPedido(UUID.randomUUID(), 1);
        consultar().andExpect(jsonPath("$.lojas[0].disponivel").value(4));
        estoque(ALDEOTA, 5, 0);
        consultar().andExpect(jsonPath("$.lojas[0].disponivel").value(2));
    }

    @Test
    void vinteReservasAoMesmoTempoNaoVendemMaisDoQueTem() throws Exception {
        estoque(ALDEOTA, 9, 0);
        List<Callable<Void>> pedidos = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            pedidos.add(() -> {
                criarPedido(UUID.randomUUID(), 1);
                return null;
            });
        }
        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            for (Future<Void> feito : executor.invokeAll(pedidos)) {
                feito.get();
            }
        }
        assertThat(saldo("reservado_app")).isEqualTo(8);
        consultar().andExpect(jsonPath("$.lojas", hasSize(0)));
    }

    @Test
    void t18EventoAtrasadoDoCdcEDescartado() {
        String antigo = movimento(ALDEOTA, 9, 0);
        estoque(ALDEOTA, 5, 0);
        legado.estoque(antigo);
        assertThat(saldo("fisico")).isEqualTo(5);
    }

    @Test
    void t19ReservaDoMonolitoSomaAsNovas() throws Exception {
        estoque(ALDEOTA, 7, 2);
        criarPedido(UUID.randomUUID(), 1);
        consultar().andExpect(jsonPath("$.lojas[0].disponivel").value(3));
    }

    @Test
    void caixaVendeAlemDaSegurancaEALojaEAvisada() {
        estoque(ALDEOTA, 3, 0);
        UUID pedido = UUID.randomUUID();
        criarPedido(pedido, 2);
        estoque(ALDEOTA, 1, 0);
        estoque(ALDEOTA, 0, 0);
        assertThat(publicados(pedido)).containsExactly("EstoqueReservado", "ReservaEmRisco");
    }

    @Test
    void estoqueQueChegaAntesDoProdutoEsperaAUnidade() {
        sku = "%013d".formatted(PRODUTO.getAndIncrement());
        estoque(ALDEOTA, 2, 0);
        assertThat(saldo("fisico")).isZero();
        legado.produto(mudanca("{\"cd_ean\":\"%s\",\"fl_fracionado\":\"S\",\"qt_por_caixa\":10}".formatted(sku)));
        assertThat(saldo("fisico")).isEqualTo(20);
    }

    @Test
    void retiradaSeguraOSaldoAteOMonolitoDarBaixa() {
        estoque(ALDEOTA, 7, 0);
        UUID pedido = UUID.randomUUID();
        criarPedido(pedido, 2);
        saga.receber(evento("PedidoRetirado", pedido,
                "{\"itensRetirados\":[{\"sku\":\"%s\",\"quantidade\":2}]}".formatted(sku)));
        assertThat(status(pedido)).isEqualTo("BAIXADA");
        assertThat(saldo("reservado_app")).isEqualTo(2);

        reservas.confirmarSaidaFisica(List.of(
                new Reserva(pedido, sku, ALDEOTA, 2)));
        assertThat(saldo("reservado_app")).isZero();
    }

    @Test
    void itemSemReceitaVoltaParaOSaldoNaRetirada() {
        estoque(ALDEOTA, 7, 0);
        UUID pedido = UUID.randomUUID();
        criarPedido(pedido, 1);
        saga.receber(evento("PedidoRetirado", pedido, "{\"itensRetirados\":[]}"));
        assertThat(status(pedido)).isEqualTo("LIBERADA");
        assertThat(saldo("reservado_app")).isZero();
    }

    @Test
    void cdcParadoMostraConsulteALoja() throws Exception {
        estoque(ALDEOTA, 7, 0);
        redis.delete("cdc:visto");
        atraso.batimento(Instant.now().minusSeconds(31));
        consultar().andExpect(jsonPath("$.consulteALoja").value(true))
                .andExpect(jsonPath("$.lojas[0].nome").value("Aldeota"))
                .andExpect(jsonPath("$.lojas[0].disponivel").isEmpty());
    }

    @Test
    void eventoForaDoContratoNaoETentadoDeNovo() {
        assertThatThrownBy(() -> saga.receber("{\"type\":\"PedidoCriado\"}")).isInstanceOf(EventoInvalidoException.class);
    }

    private ResultActions consultar() throws Exception {
        return http.perform(get("/api/disponibilidade/" + sku).param("lat", "-3.7372").param("lon", "-38.5020"));
    }

    private void criarPedido(UUID pedido, int quantidade) {
        saga.receber(evento("PedidoCriado", pedido, pedidoCom(quantidade)));
    }

    private String pedidoCom(int quantidade) {
        return "{\"lojaId\":12,\"total\":10.00,\"itens\":[{\"sku\":\"%s\",\"quantidade\":%d,\"classe\":\"LIVRE\"}]}"
                .formatted(sku, quantidade);
    }

    private void estoque(int loja, int atual, int web) {
        legado.estoque(movimento(loja, atual, web));
    }

    private String movimento(int loja, int atual, int web) {
        return mudanca("{\"cd_loja\":%d,\"cd_ean\":\"%s\",\"qt_atual\":\"%d.0000\",\"qt_reservada_web\":\"%d.0000\"}"
                .formatted(loja, sku, atual, web));
    }

    private static String mudanca(String linha) {
        return "{\"before\":null,\"after\":%s,\"op\":\"u\",\"source\":{\"lsn\":%d,\"ts_ms\":%d}}"
                .formatted(linha, POSICAO.incrementAndGet(), System.currentTimeMillis());
    }

    private int saldo(String coluna) {
        return jdbc.queryForObject("SELECT " + coluna + " FROM saldo_loja WHERE sku = ? AND loja_id = 12",
                Integer.class, sku);
    }

    private String status(UUID pedido) {
        return jdbc.queryForObject("SELECT status FROM reserva WHERE pedido_id = ?", String.class, pedido);
    }
}
