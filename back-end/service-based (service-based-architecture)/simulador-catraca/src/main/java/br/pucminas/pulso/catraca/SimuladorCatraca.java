package br.pucminas.pulso.catraca;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Command line turnstile. Each line read is a card code; the answer is what the display would show.
 * Configured by PULSO_URL, CATRACA and CHAVE_CATRACA.
 */
public final class SimuladorCatraca {

    private static final long SINCRONIZAR_A_CADA_MINUTOS = 5;

    private SimuladorCatraca() {
    }

    public static void main(String[] args) throws IOException {
        String identificador = variavel("CATRACA", "SAV-01");
        Catraca catraca = new Catraca(identificador,
                new ClienteAcesso(URI.create(variavel("PULSO_URL", "http://localhost:8080")),
                        variavel("CHAVE_CATRACA", "chave-catraca-sav-01-local"), identificador),
                Clock.system(ZoneId.of("America/Sao_Paulo")));

        ScheduledExecutorService agenda = Executors.newSingleThreadScheduledExecutor(Thread.ofVirtual().factory());
        agenda.scheduleWithFixedDelay(catraca::sincronizar, 0, SINCRONIZAR_A_CADA_MINUTOS, TimeUnit.MINUTES);

        System.out.println("Catraca " + identificador + ". Digite o código da carteirinha (linha vazia encerra).");
        BufferedReader entrada = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String linha = entrada.readLine(); linha != null && !linha.isBlank(); linha = entrada.readLine()) {
            Decisao decisao = catraca.passar(linha.strip());
            System.out.printf("%s | %s | %s%n", decisao.liberar() ? "LIBERADA" : "NEGADA", decisao.mensagemVisor(),
                    decisao.modo());
        }
        agenda.shutdownNow();
        catraca.sincronizar();
    }

    private static String variavel(String nome, String padrao) {
        String valor = System.getenv(nome);
        return valor == null || valor.isBlank() ? padrao : valor;
    }
}
