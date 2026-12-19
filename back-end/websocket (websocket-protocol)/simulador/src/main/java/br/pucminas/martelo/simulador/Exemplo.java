package br.pucminas.martelo.simulador;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.JsonNode;

/** Section 16 in real time: two and a half minutes, with Beatriz losing the signal and two bids at once. */
final class Exemplo {

    private static final LocalTime ABERTURA = LocalTime.parse("20:30:00");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final int DURACAO_DO_LOTE_S = 120;

    private final Cenario cenario;
    private final CountDownLatch encerrado = new CountDownLatch(1);
    private volatile Instant abertoEm;

    Exemplo(Configuracao configuracao) {
        this.cenario = new Cenario(configuracao);
    }

    boolean executar() throws InterruptedException {
        cenario.cadastrar("Leilão Nelore de Primavera", DURACAO_DO_LOTE_S);
        cenario.habilitar("antonio", "Uberaba/MG", "150000.00");
        cenario.habilitar("beatriz", "Goiânia/GO", "120000.00");
        cenario.habilitar("carlos", "Campo Grande/MS", "105000.00");
        ClienteVirtual leiloeiro = conectar("leiloeiro", this::narrar);
        ClienteVirtual antonio = conectar("antonio", mensagem -> soParaEle("Antônio", mensagem));
        ClienteVirtual beatriz = conectar("beatriz", mensagem -> soParaEle("Beatriz", mensagem));
        ClienteVirtual carlos = conectar("carlos", mensagem -> soParaEle("Carlos", mensagem));

        leiloeiro.comandar("ABRIR_LOTE", Cenario.LOTE);
        while (abertoEm == null) {
            Thread.sleep(10);
        }
        lancar(antonio, "20:30:05", "2800.00", "a-1");
        lancar(beatriz, "20:30:20", "2850.00", "b-1");
        lancar(carlos, "20:30:41", "2900.00", "c-1");
        lancar(antonio, "20:30:58", "2950.00", "a-2");
        lancar(beatriz, "20:31:06", "3000.00", "b-2");
        esperarAte("20:31:10");
        System.out.println("   (o 4G da Beatriz cai)");
        beatriz.perderSinal();
        lancar(carlos, "20:31:11", "3050.00", "c-2");
        lancar(antonio, "20:31:14", "3100.00", "a-3");
        lancar(carlos, "20:31:17", "3150.00", "c-3");
        esperarAte("20:31:18");
        System.out.println("   (o sinal volta)");
        beatriz.conectar();
        esperarAte("20:31:30.412");
        Thread.ofVirtual().start(() -> antonio.lancar(Cenario.LOTE, "3200.00", "a-4"));
        Thread.ofVirtual().start(() -> carlos.lancar(Cenario.LOTE, "3200.00", "c-4"));
        lancar(beatriz, "20:31:41", "3250.00", "b-3");
        lancar(carlos, "20:31:48", "3300.00", "c-5");
        lancar(beatriz, "20:32:05", "3350.00", "b-4");
        lancar(carlos, "20:32:20", "3400.00", "c-6");
        encerrado.await(60, TimeUnit.SECONDS);
        return conferir();
    }

    private ClienteVirtual conectar(String usuario, java.util.function.Consumer<JsonNode> aoReceber) {
        ClienteVirtual cliente = cenario.cliente(usuario, new Relatorio(), aoReceber);
        cliente.conectar();
        return cliente;
    }

    private void lancar(ClienteVirtual quem, String hora, String valor, String idCliente)
            throws InterruptedException {
        esperarAte(hora);
        quem.lancar(Cenario.LOTE, valor, idCliente);
    }

    private void esperarAte(String hora) throws InterruptedException {
        Instant quando = abertoEm.plus(Duration.between(ABERTURA, LocalTime.parse(hora)));
        Thread.sleep(Duration.between(Instant.now(), quando).isNegative() ? Duration.ZERO
                : Duration.between(Instant.now(), quando));
    }

    /** The public events, as the auctioneer's panel sees them, with the hours of section 16. */
    private void narrar(JsonNode mensagem) {
        if (!mensagem.has("seq") || mensagem.path("tipo").asText().equals("ESTADO_LOTE")) {
            return;
        }
        JsonNode dados = mensagem.path("dados");
        Instant instante = Instant.parse(dados.path("instante").asText());
        if (mensagem.path("tipo").asText().equals("LOTE_ABERTO")) {
            abertoEm = instante;
        }
        System.out.printf("%2d  %s  %-14s %s%s fim %s%s%n", mensagem.path("seq").asLong(), hora(instante),
                mensagem.path("tipo").asText(), dados.path("comprador").asText(dados.path("vencedor").asText("")),
                " " + dados.path("valor").asText(dados.path("valorPorCabeca").asText("")),
                dados.has("fimPrevisto") ? hora(Instant.parse(dados.path("fimPrevisto").asText())) : "-",
                dados.path("prorrogado").asBoolean() ? " (prorrogado)" : "");
        if (mensagem.path("tipo").asText().equals("LOTE_ENCERRADO")) {
            encerrado.countDown();
        }
    }

    private void soParaEle(String quem, JsonNode mensagem) {
        String tipo = mensagem.path("tipo").asText();
        if (tipo.equals("LANCE_RECUSADO") || tipo.equals("ARREMATE")) {
            System.out.printf("    só para %s: %s %s%n", quem, tipo, mensagem.path("dados"));
        } else if (mensagem.at("/dados/recuperado").asBoolean()) {
            System.out.printf("    %s recupera a seq %d%n", quem, mensagem.path("seq").asLong());
        }
    }

    /** The clock of the run shown as if it had started at 20:30:00. */
    private String hora(Instant instante) {
        Duration desdeAAbertura = Duration.between(abertoEm == null ? instante : abertoEm, instante);
        return ABERTURA.plus(desdeAAbertura).format(HORA);
    }

    private boolean conferir() {
        JsonNode arremate = cenario.arremates().path(0);
        long eventos = cenario.eventos().size();
        long recusados = 0;
        long lances = 0;
        for (JsonNode lance : cenario.lances()) {
            lances++;
            recusados += lance.path("motivo").isNull() ? 0 : 1;
        }
        boolean aprovado = arremate.path("vencedor").asText().startsWith("Beatriz")
                && arremate.path("totalLote").asText().equals("100500.00")
                && arremate.path("comissao").asText().equals("5025.00")
                && arremate.path("totalComprador").asText().equals("105525.00")
                && eventos == 14 && lances == 14 && recusados == 2;
        System.out.printf("RESULTADO %s: %s | %d eventos, %d lances, %d recusados%n", aprovado ? "OK" : "FALHOU",
                arremate, eventos, lances, recusados);
        return aprovado;
    }
}
