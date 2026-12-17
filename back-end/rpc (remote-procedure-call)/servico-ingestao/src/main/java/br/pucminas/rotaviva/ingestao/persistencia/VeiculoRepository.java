package br.pucminas.rotaviva.ingestao.persistencia;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * The fleet register. Every position needs it (who sent it, does the vehicle exist), so found vehicles
 * are kept in memory; the register changes rarely and only through the database in the MVP.
 */
@Repository
public class VeiculoRepository {

    private static final RowMapper<Veiculo> VEICULO = (linha, n) -> new Veiculo(
            linha.getInt("id"), linha.getString("placa"), linha.getString("descricao"),
            linha.getLong("motorista_atual"), linha.getString("certificado_cn"));

    private final JdbcClient jdbc;
    private final Map<Integer, Veiculo> porId = new ConcurrentHashMap<>();
    private final Map<String, Veiculo> porCertificado = new ConcurrentHashMap<>();

    public VeiculoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Veiculo> porId(int id) {
        Veiculo emMemoria = porId.get(id);
        if (emMemoria != null) {
            return Optional.of(emMemoria);
        }
        return jdbc.sql("SELECT * FROM veiculo WHERE id = ?").param(id).query(VEICULO).optional()
                .map(this::lembrar);
    }

    /** Section 18: the tracker is the vehicle whose certificado_cn is the CN of the client certificate. */
    public Optional<Veiculo> porCertificado(String nomeDoCertificado) {
        Veiculo emMemoria = porCertificado.get(nomeDoCertificado);
        if (emMemoria != null) {
            return Optional.of(emMemoria);
        }
        return jdbc.sql("SELECT * FROM veiculo WHERE certificado_cn = ?").param(nomeDoCertificado)
                .query(VEICULO).optional().map(this::lembrar);
    }

    private Veiculo lembrar(Veiculo veiculo) {
        porId.put(veiculo.id(), veiculo);
        porCertificado.put(veiculo.certificadoCn(), veiculo);
        return veiculo;
    }
}
