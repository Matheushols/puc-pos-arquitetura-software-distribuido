package br.pucminas.plantao.exemplo;

import br.pucminas.plantao.modelo.cifra.Cifrador;
import org.flywaydb.core.api.MigrationVersion;
import org.flywaydb.core.api.migration.Context;
import org.flywaydb.core.api.migration.JavaMigration;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Section 20.6: the eleven patients of section 16, arrived on Friday 2026-12-18 and waiting for triage. It is a
 * Java migration because name and CPF are encrypted with the application key, which SQL does not know.
 */
@Component
public class PacientesDeExemplo implements JavaMigration {

    static final LocalDate SEXTA = LocalDate.of(2026, 12, 18);

    private static final List<Exemplo> PACIENTES = List.of(
            new Exemplo("P01", "Ana Souza", "12345678909", "18:40"),
            new Exemplo("P02", "João Moreira", "23456789173", "18:41"),
            new Exemplo("P03", "Rita Campos", "34567891228", "18:43"),
            new Exemplo("P04", "Marcos Ferreira", "45678912364", "18:45"),
            new Exemplo("P05", "Luiza Prado", "56789123482", "18:46"),
            new Exemplo("P06", "Carlos Ribeiro", "67891234582", "18:48"),
            new Exemplo("P07", "Tânia Alves", "78912345664", "18:50"),
            new Exemplo("P08", "Elisa Nunes", "89123456728", "18:52"),
            new Exemplo("P09", "Gustavo Oliveira", "91234567873", "18:54"),
            new Exemplo("P10", "Vera Barbosa", "13579246828", "18:56"),
            new Exemplo("P11", "Sérgio Dias", "24681357928", "18:58"));

    private final Cifrador cifrador;

    public PacientesDeExemplo(Cifrador cifrador) {
        this.cifrador = cifrador;
    }

    @Override
    public void migrate(Context context) throws SQLException {
        Connection conexao = context.getConnection();
        try (PreparedStatement paciente = conexao.prepareStatement("""
                INSERT INTO paciente (id, nome_cifrado, cpf_cifrado, cpf_hash) VALUES (?, ?, ?, ?)""");
             PreparedStatement atendimento = conexao.prepareStatement("""
                INSERT INTO atendimento (id, paciente_id, senha, data_plantao, chegada, status)
                VALUES (?, ?, ?, ?, ?, 'AGUARDANDO_TRIAGEM')""")) {
            for (Exemplo exemplo : PACIENTES) {
                UUID pacienteId = UUID.randomUUID();
                paciente.setObject(1, pacienteId);
                paciente.setString(2, cifrador.cifrar(exemplo.nome()));
                paciente.setString(3, cifrador.cifrar(exemplo.cpf()));
                paciente.setString(4, cifrador.hashDeBusca(exemplo.cpf()));
                paciente.executeUpdate();

                atendimento.setObject(1, UUID.randomUUID());
                atendimento.setObject(2, pacienteId);
                atendimento.setString(3, exemplo.senha());
                atendimento.setObject(4, SEXTA);
                atendimento.setTimestamp(5, Timestamp.from(
                        OffsetDateTime.parse(SEXTA + "T" + exemplo.chegada() + ":00-03:00").toInstant()));
                atendimento.executeUpdate();
            }
        }
    }

    @Override
    public MigrationVersion getVersion() {
        return MigrationVersion.fromVersion("4");
    }

    @Override
    public String getDescription() {
        return "pacientes de exemplo";
    }

    @Override
    public Integer getChecksum() {
        return null;
    }

    @Override
    public boolean canExecuteInTransaction() {
        return true;
    }

    private record Exemplo(String senha, String nome, String cpf, String chegada) {
    }
}
