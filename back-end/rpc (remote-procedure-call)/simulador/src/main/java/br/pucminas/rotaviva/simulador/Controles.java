package br.pucminas.rotaviva.simulador;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Component;

/**
 * Reads the files written by /app/sem-sinal.sh and /app/desviar.sh: each holds the epoch second until
 * which the truck is without signal, or off its route.
 */
@Component
public class Controles {

    private final Path pasta;
    private final Clock relogio;

    public Controles(PropriedadesSimulador propriedades, Clock relogio) {
        this.pasta = propriedades.controle();
        this.relogio = relogio;
    }

    public boolean semSinal(int veiculoId) {
        return ativo(veiculoId + ".sem-sinal");
    }

    public boolean desviado(int veiculoId) {
        return ativo(veiculoId + ".desvio");
    }

    private boolean ativo(String arquivo) {
        Path caminho = pasta.resolve(arquivo);
        if (!Files.exists(caminho)) {
            return false;
        }
        try {
            long ate = Long.parseLong(Files.readString(caminho).trim());
            return relogio.instant().isBefore(Instant.ofEpochSecond(ate));
        } catch (IOException | NumberFormatException e) {
            return false;
        }
    }
}
