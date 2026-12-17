package br.pucminas.rotaviva.ingestao.persistencia;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.HexFormat;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

import br.pucminas.rotaviva.ingestao.cifra.Cifrador;

/**
 * Fictitious fleet of the example and of the simulator: trucks 1001 to 1020 and 1042 (section 16),
 * each with the tracker certificate issued by docker/certs/gerar.sh. Java migration because the
 * drivers' names are stored encrypted with the key of the environment.
 */
@Component
class V2__frota_do_exemplo extends BaseJavaMigration {

    static final long SERGIO = 42;
    private static final int CAMINHAO_DO_EXEMPLO = 1042;

    private final Cifrador cifrador;

    V2__frota_do_exemplo(Cifrador cifrador) {
        this.cifrador = cifrador;
    }

    @Override
    public void migrate(Context contexto) throws SQLException {
        try (PreparedStatement motorista = contexto.getConnection().prepareStatement(
                "INSERT INTO motorista (id, nome_cifrado, cnh_hash) VALUES (?, ?, ?)");
             PreparedStatement veiculo = contexto.getConnection().prepareStatement(
                "INSERT INTO veiculo (id, placa, descricao, motorista_atual, certificado_cn) VALUES (?, ?, ?, ?, ?)")) {
            for (int numero = 1; numero <= 20; numero++) {
                int caminhao = 1000 + numero;
                inserirMotorista(motorista, numero, "Motorista %02d".formatted(numero), "0000000%04d".formatted(numero));
                inserirVeiculo(veiculo, caminhao, "RVV-%d%s%02d".formatted(numero % 10, (char) ('A' + numero % 26), numero),
                        "Caminhao simulado " + caminhao, numero);
            }
            inserirMotorista(motorista, SERGIO, "Sergio", "00000001042");
            inserirVeiculo(veiculo, CAMINHAO_DO_EXEMPLO, "RVV1A42", "Caminhao bau, Contagem-Vitoria", SERGIO);
            motorista.executeBatch();
            veiculo.executeBatch();
        }
    }

    private void inserirMotorista(PreparedStatement comando, long id, String nome, String cnh) throws SQLException {
        comando.setLong(1, id);
        comando.setString(2, cifrador.cifrar(nome));
        comando.setString(3, sha256(cnh));
        comando.addBatch();
    }

    private static void inserirVeiculo(PreparedStatement comando, int id, String placa, String descricao,
            long motorista) throws SQLException {
        comando.setInt(1, id);
        comando.setString(2, placa.replace("-", ""));
        comando.setString(3, descricao);
        comando.setLong(4, motorista);
        comando.setString(5, "veiculo-" + id);
        comando.addBatch();
    }

    private static String sha256(String texto) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
