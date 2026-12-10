package br.pucminas.plateia.unidade.config;

import br.pucminas.plateia.unidade.grade.PropriedadesGrade;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/** Everything a unit reads from the environment. Note: no database settings at all (section 19.2). */
@ConfigurationProperties("plateia")
public record PropriedadesUnidade(
        Hazelcast hazelcast,
        Segredos segredos,
        String chaveProdutora,
        Reserva reserva,
        Fila fila,
        Bomba bomba) {

    public record Hazelcast(String nomeCluster, String descoberta, List<String> membros, int porta) {

        public PropriedadesGrade paraGrade() {
            return new PropriedadesGrade(nomeCluster, descoberta, membros, porta);
        }
    }

    public record Segredos(String hashCpf, String cifraCpf, String qr, String admissao, String webhook) {
    }

    public record Reserva(Duration duracao) {
    }

    public record Fila(Duration janela, int ritmoPorMinuto) {
    }

    public record Bomba(int limitePendentes) {
    }
}
