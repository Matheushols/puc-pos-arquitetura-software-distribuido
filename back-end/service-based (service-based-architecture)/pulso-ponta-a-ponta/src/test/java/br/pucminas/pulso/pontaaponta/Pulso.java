package br.pucminas.pulso.pontaaponta;

import br.pucminas.pulso.acesso.AcessoApplication;
import br.pucminas.pulso.aulas.AulasApplication;
import br.pucminas.pulso.banco.BancoPulso;
import br.pucminas.pulso.banco.Servico;
import br.pucminas.pulso.financeiro.FinanceiroApplication;
import br.pucminas.pulso.matriculas.MatriculasApplication;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The four services, each a Spring application of its own with its own configuration file, database user and port,
 * talking over real HTTP. They share the JVM only to share the clock.
 */
final class Pulso implements AutoCloseable {

    static final BancoPulso BANCO = BancoPulso.iniciar();

    private static final Map<Servico, Class<?>> APLICACOES = Map.of(
            Servico.MATRICULAS, MatriculasApplication.class,
            Servico.FINANCEIRO, FinanceiroApplication.class,
            Servico.ACESSO, AcessoApplication.class,
            Servico.AULAS, AulasApplication.class);

    final RelogioCompartilhado relogio = new RelogioCompartilhado();

    private final boolean usarRelogioCompartilhado;

    private final Map<Servico, ConfigurableApplicationContext> contextos = new EnumMap<>(Servico.class);
    private final Map<Servico, Integer> portas = new EnumMap<>(Servico.class);
    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json = new ObjectMapper();

    private Pulso(boolean usarRelogioCompartilhado) {
        this.usarRelogioCompartilhado = usarRelogioCompartilhado;
    }

    /** The services share a clock the test moves by hand. */
    static Pulso subir() {
        return subir(true);
    }

    /** The services with their own system clock, exactly as their containers start them. */
    static Pulso subirComoEmProducao() {
        return subir(false);
    }

    /** Financeiro comes first: Matriculas needs its address for the internal call. */
    private static Pulso subir(boolean usarRelogioCompartilhado) {
        Pulso pulso = new Pulso(usarRelogioCompartilhado);
        BANCO.executarComoAdmin("""
                truncate aulas.penalidade_reserva, aulas.reserva, aulas.aula restart identity cascade;
                truncate acesso.passagem restart identity cascade;
                truncate financeiro.bloqueio_financeiro, financeiro.pagamento, financeiro.mensalidade restart identity cascade;
                truncate matriculas.congelamento, matriculas.matricula, comum.aluno restart identity cascade""");
        for (Servico servico : List.of(Servico.FINANCEIRO, Servico.MATRICULAS, Servico.ACESSO, Servico.AULAS)) {
            pulso.ligar(servico);
        }
        return pulso;
    }

    /** Starts a service; after a restart it gets the same port back, as a container would. */
    void ligar(Servico servico) {
        List<String> argumentos = new ArrayList<>(List.of(
                "--spring.config.location=file:" + configuracao(servico),
                "--server.port=" + portas.getOrDefault(servico, 0),
                "--spring.datasource.url=" + BANCO.url(),
                "--spring.datasource.username=" + servico.usuario(),
                "--spring.datasource.password=" + servico.senha(),
                "--pulso.agendamento.habilitado=false",
                "--spring.main.banner-mode=off",
                "--spring.jmx.enabled=false"));
        if (servico == Servico.MATRICULAS) {
            argumentos.add("--pulso.financeiro.url=" + url(Servico.FINANCEIRO));
        }
        SpringApplicationBuilder aplicacao = new SpringApplicationBuilder(APLICACOES.get(servico));
        if (usarRelogioCompartilhado) {
            aplicacao.initializers(ctx -> ctx.getBeanFactory().registerSingleton("relogioCompartilhado", relogio));
        }
        ConfigurableApplicationContext contexto = aplicacao.run(argumentos.toArray(String[]::new));
        contextos.put(servico, contexto);
        portas.put(servico, Integer.valueOf(contexto.getEnvironment().getProperty("local.server.port")));
    }

    void desligar(Servico servico) {
        contextos.remove(servico).close();
    }

    <T> T bean(Servico servico, Class<T> tipo) {
        return contextos.get(servico).getBean(tipo);
    }

    String url(Servico servico) {
        return "http://localhost:" + portas.get(servico);
    }

    Resposta get(Servico servico, String caminho) {
        return enviar(servico, caminho, HttpRequest.newBuilder().GET(), Map.of());
    }

    Resposta post(Servico servico, String caminho, String corpo) {
        return post(servico, caminho, corpo, Map.of());
    }

    Resposta post(Servico servico, String caminho, String corpo, Map<String, String> cabecalhos) {
        return enviar(servico, caminho, HttpRequest.newBuilder().POST(HttpRequest.BodyPublishers.ofString(corpo)),
                cabecalhos);
    }

    Resposta delete(Servico servico, String caminho) {
        return enviar(servico, caminho, HttpRequest.newBuilder().DELETE(), Map.of());
    }

    private Resposta enviar(Servico servico, String caminho, HttpRequest.Builder pedido, Map<String, String> cabecalhos) {
        pedido.uri(URI.create(url(servico) + caminho)).header("Content-Type", "application/json");
        cabecalhos.forEach(pedido::header);
        try {
            HttpResponse<String> resposta = http.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
            String corpo = resposta.body();
            return new Resposta(resposta.statusCode(), corpo.isBlank() ? json.nullNode() : json.readTree(corpo));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** Each service reads its own application.yml, exactly as its container does. */
    private static Path configuracao(Servico servico) {
        Path pasta = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(pasta.resolve(servico.modulo()))) {
            pasta = pasta.getParent();
        }
        return pasta.resolve(servico.modulo()).resolve("src/main/resources/application.yml");
    }

    @Override
    public void close() {
        List.copyOf(contextos.keySet()).forEach(this::desligar);
    }
}
