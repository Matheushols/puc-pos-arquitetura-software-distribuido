package br.pucminas.navalha.modelo.servicos;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** RN09: a client with too many recent no-shows pays a deposit to book again in the same salon. Plain Java. */
public final class PoliticaFaltas {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private final int limite;
    private final Duration janela;
    private final BigDecimal percentualSinal;

    public PoliticaFaltas(int limite, int janelaDias, int percentualSinal) {
        this.limite = limite;
        this.janela = Duration.ofDays(janelaDias);
        this.percentualSinal = BigDecimal.valueOf(percentualSinal);
    }

    public Instant inicioDaJanela(Instant agora) {
        return agora.minus(janela);
    }

    /** {@code faltas} are the starts of the client's no-shows; only those inside the window count. */
    public boolean exigeSinal(List<Instant> faltas, Instant agora) {
        Instant inicio = inicioDaJanela(agora);
        long recentes = faltas.stream().filter(f -> !f.isBefore(inicio) && !f.isAfter(agora)).count();
        return recentes >= limite;
    }

    public BigDecimal valorSinal(BigDecimal preco) {
        return preco.multiply(percentualSinal).divide(CEM, 2, RoundingMode.HALF_UP);
    }

    public int percentualSinal() {
        return percentualSinal.intValue();
    }
}
