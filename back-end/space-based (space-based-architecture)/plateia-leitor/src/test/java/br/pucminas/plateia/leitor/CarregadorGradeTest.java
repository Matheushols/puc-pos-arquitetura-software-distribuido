package br.pucminas.plateia.leitor;

import br.pucminas.plateia.modelo.ContadorSetor;
import br.pucminas.plateia.modelo.CotaCpf;
import br.pucminas.plateia.modelo.CotaShow;
import br.pucminas.plateia.modelo.EstadoLugar;
import br.pucminas.plateia.modelo.Ingresso;
import br.pucminas.plateia.modelo.Lugar;
import br.pucminas.plateia.modelo.NomesGrade;
import br.pucminas.plateia.modelo.Reserva;
import br.pucminas.plateia.modelo.Setor;
import com.hazelcast.client.HazelcastClient;
import com.hazelcast.client.config.ClientConfig;
import com.hazelcast.config.Config;
import com.hazelcast.core.Hazelcast;
import com.hazelcast.core.HazelcastInstance;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The reader against the Compose database image and a grid member started in the test process. */
class CarregadorGradeTest {

    private static final String A = "a".repeat(64);
    private static final String B = "b".repeat(64);

    private static PostgreSQLContainer<?> postgres;
    private static HazelcastInstance membro;
    private static HazelcastInstance cliente;
    private static JdbcTemplate jdbc;

    @BeforeAll
    static void iniciar() {
        postgres = new PostgreSQLContainer<>("postgres:16-alpine").withDatabaseName("plateia")
                .withInitScript("db/01_banco.sql");
        postgres.start();
        jdbc = new JdbcTemplate(new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword()));
        String cluster = "leitor-" + UUID.randomUUID();
        Config config = new Config().setClusterName(cluster);
        config.getNetworkConfig().setPort(5901).getJoin().getAutoDetectionConfig().setEnabled(false);
        config.getNetworkConfig().getJoin().getMulticastConfig().setEnabled(false);
        membro = Hazelcast.newHazelcastInstance(config);
        ClientConfig clienteConfig = new ClientConfig().setClusterName(cluster);
        clienteConfig.getNetworkConfig().addAddress("127.0.0.1:5901");
        cliente = HazelcastClient.newHazelcastClient(clienteConfig);
        popularBanco();
    }

    @AfterAll
    static void parar() {
        cliente.shutdown();
        membro.shutdown();
        postgres.stop();
    }

    /**
     * Seat 1 sold, seat 2 held by an active reservation, seat 3 held by a reservation whose change was lost.
     * Standing: one ticket sold, two held (one half price).
     */
    private static void popularBanco() {
        jdbc.execute("""
                INSERT INTO show VALUES ('turne', 'Turnê Horizonte', 'Mineirão', '2026-12-12T13:00:00Z',
                                         '2027-02-10T23:00:00Z', 15, 6, 0.10, 1);
                INSERT INTO setor VALUES
                  ('CI', 'turne', 'Cadeira Inferior', 'NUMERADO', 520.00, 5,
                   '[{"nome":"C","filas":1,"lugaresPorFila":5}]', 1),
                  ('PISTA', 'turne', 'Pista', 'PISTA', 380.00, 10, '[]', 1);
                INSERT INTO lugar VALUES
                  ('CI-C-1-1', 'CI', 'C-1', 1, 'VENDIDO', 'R1', 3),
                  ('CI-C-1-2', 'CI', 'C-1', 2, 'RESERVADO', 'R2', 2),
                  ('CI-C-1-3', 'CI', 'C-1', 3, 'RESERVADO', 'R-PERDIDA', 2),
                  ('CI-C-1-4', 'CI', 'C-1', 4, 'DISPONIVEL', NULL, 1),
                  ('CI-C-1-5', 'CI', 'C-1', 5, 'DISPONIVEL', NULL, 1),
                  ('PISTA-000001', 'PISTA', NULL, 1, 'VENDIDO', 'R3', 1);
                INSERT INTO reserva VALUES
                  ('R1', 'turne', 'CI', 'PAGA', 260, 26, 286, now(), now() + interval '10 minutes', 'PAG-1', 3),
                  ('R2', 'turne', 'CI', 'ATIVA', 520, 52, 572, now(), now() + interval '10 minutes', NULL, 1),
                  ('R3', 'turne', 'PISTA', 'PAGA', 380, 38, 418, now(), now() + interval '10 minutes', 'PAG-3', 3),
                  ('R4', 'turne', 'PISTA', 'ATIVA', 570, 57, 627, now(), now() + interval '10 minutes', NULL, 1),
                  ('R5', 'turne', 'PISTA', 'EXPIRADA', 380, 38, 418, now(), now(), NULL, 2);
                """);
        jdbc.update("""
                INSERT INTO item_reserva (reserva_id, ordem, lugar_id, hash_cpf, cpf_cifrado, tipo, preco) VALUES
                  ('R1', 0, 'CI-C-1-1', ?, 'x', 'MEIA', 260),
                  ('R2', 0, 'CI-C-1-2', ?, 'x', 'INTEIRA', 520),
                  ('R3', 0, 'PISTA-000001', ?, 'x', 'INTEIRA', 380),
                  ('R4', 0, NULL, ?, 'x', 'INTEIRA', 380),
                  ('R4', 1, NULL, ?, 'x', 'MEIA', 190),
                  ('R5', 0, NULL, ?, 'x', 'INTEIRA', 380)""", A, B, A, A, B, B);
        jdbc.execute("""
                INSERT INTO ingresso VALUES
                  ('I-1', 'R1', 'turne', 'CI', 'CI-C-1-1', 'MEIA', '%s', 'x', 'qr1', false, NULL, 1),
                  ('I-3', 'R3', 'turne', 'PISTA', 'PISTA-000001', 'INTEIRA', '%s', 'x', 'qr3', true, now(), 2)
                """.formatted(A, A));
    }

    @Test
    void t19_carregaAGradeDoBancoDerivandoContadoresECotasEMarcaPronta() {
        CarregadorGrade carregador = new CarregadorGrade(jdbc, cliente);
        assertThat(carregador.gradeJaPronta()).isFalse();

        carregador.carregar();
        carregador.marcarPronta();

        assertThat(carregador.gradeJaPronta()).isTrue();
        assertThat(membro.<String, Setor>getReplicatedMap(NomesGrade.SETORES).get("CI").blocos()).hasSize(1);
        assertThat(membro.<String, ContadorSetor>getMap(NomesGrade.CONTADORES).get("CI"))
                .isEqualTo(new ContadorSetor("CI", 3, 1, 1));
        assertThat(membro.<String, ContadorSetor>getMap(NomesGrade.CONTADORES).get("PISTA"))
                .isEqualTo(new ContadorSetor("PISTA", 7, 2, 1));
        assertThat(membro.<String, CotaShow>getMap(NomesGrade.COTAS).get("turne"))
                .isEqualTo(new CotaShow("turne", 2, 6));
        assertThat(membro.<String, CotaCpf>getMap(NomesGrade.COTAS_CPF).get(NomesGrade.chaveCotaCpf("turne", A)))
                .isEqualTo(new CotaCpf(A, 3));
        assertThat(membro.<String, CotaCpf>getMap(NomesGrade.COTAS_CPF).get(NomesGrade.chaveCotaCpf("turne", B)))
                .isEqualTo(new CotaCpf(B, 2));
        Reserva vendida = membro.<String, Reserva>getMap(NomesGrade.RESERVAS).get("R1");
        assertThat(vendida.ingressos()).containsExactly("I-1");
        assertThat(membro.<String, Ingresso>getMap(NomesGrade.INGRESSOS).get("I-3").utilizado()).isTrue();
    }

    @Test
    void lugarPresoPorReservaQueNaoSobreviveuVoltaAoEstoque() {
        new CarregadorGrade(jdbc, cliente).carregar();

        Lugar orfao = membro.<String, Lugar>getMap(NomesGrade.LUGARES).get("CI-C-1-3");
        assertThat(orfao.estado()).isEqualTo(EstadoLugar.DISPONIVEL);
        assertThat(orfao.versao()).isEqualTo(3);
        assertThat(membro.<String, Lugar>getMap(NomesGrade.LUGARES).get("CI-C-1-2").estado())
                .isEqualTo(EstadoLugar.RESERVADO);
    }

    @Test
    void atrasoEhOQueFoiEscritoMenosOQueOGravadorConfirmou() {
        TopicPartition p0 = new TopicPartition("plateia.mudancas", 0);
        TopicPartition p1 = new TopicPartition("plateia.mudancas", 1);

        assertThat(EsperaGravador.atraso(Map.of(p0, 10L, p1, 5L), Map.of(p0, new OffsetAndMetadata(10))))
                .isEqualTo(5);
        assertThat(EsperaGravador.atraso(Map.of(p0, 0L), Map.of())).isZero();
    }
}
