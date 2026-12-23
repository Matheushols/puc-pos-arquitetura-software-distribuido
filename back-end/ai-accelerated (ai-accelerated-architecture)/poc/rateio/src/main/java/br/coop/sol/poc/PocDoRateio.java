package br.coop.sol.poc;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Map;

/** Section 11.2: 40 thousand statements in less than 5 minutes, with the result of the reference for a thousand. */
public final class PocDoRateio {

    private static final Duration CRITERIO = Duration.ofMinutes(5);
    private static final int CASOS_COMPARADOS = 1000;

    private PocDoRateio() {
    }

    public static void main(String[] args) throws SQLException {
        Map<String, String> ambiente = System.getenv();
        int assinantes = Integer.parseInt(ambiente.getOrDefault("ASSINANTES", "40000"));
        VersaoDoCalculo versao = VersaoDoCalculo.doNome(ambiente.getOrDefault("VERSAO_CALCULO", "sql-em-lote"));
        try (Connection banco = DriverManager.getConnection(
                ambiente.getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/poc"),
                ambiente.getOrDefault("DB_USER", "poc"), ambiente.getOrDefault("DB_PASSWORD", "poc"))) {
            System.exit(medir(banco, versao, assinantes) ? 0 : 1);
        }
    }

    private static boolean medir(Connection banco, VersaoDoCalculo versao, int assinantes) throws SQLException {
        GeradorDeDados.gerar(banco, assinantes);
        long inicio = System.nanoTime();
        int calculados = versao.calcular(banco);
        Duration tempo = Duration.ofNanos(System.nanoTime() - inicio);
        int divergentes = Referencia.divergentes(banco, CASOS_COMPARADOS);

        boolean confirmada = calculados == assinantes && divergentes == 0 && tempo.compareTo(CRITERIO) < 0;
        System.out.printf("versao=%s assinantes=%d calculados=%d tempo=%.1fs criterio=%ds divergentes=%d/%d hipotese=%s%n",
                versao.nome(), assinantes, calculados, tempo.toMillis() / 1000.0, CRITERIO.toSeconds(), divergentes,
                Math.min(CASOS_COMPARADOS, assinantes), confirmada ? "CONFIRMADA" : "REFUTADA");
        return confirmada;
    }
}
