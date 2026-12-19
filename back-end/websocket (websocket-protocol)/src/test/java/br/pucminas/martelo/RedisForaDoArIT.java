package br.pucminas.martelo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;

import br.pucminas.martelo.teste.ClienteDeTeste;
import br.pucminas.martelo.teste.InstanciaDeTeste;
import br.pucminas.martelo.teste.Pregao;

/** Section 11.3: Redis only has to be fast. Without it, the events come from PostgreSQL. */
class RedisForaDoArIT {

    @Test
    void pregaoContinuaParaQuemJaEstaConectado() {
        try (GenericContainer<?> redis = InstanciaDeTeste.novoRedis()) {
            redis.start();
            try (InstanciaDeTeste um = InstanciaDeTeste.subirComRedis(redis, "martelo-sem-redis-1");
                 InstanciaDeTeste dois = InstanciaDeTeste.subirComRedis(redis, "martelo-sem-redis-2")) {
                Pregao pregao = new Pregao(um).abrir();
                try (ClienteDeTeste antonio = pregao.conectar(um, pregao.comprador("Antônio"));
                     ClienteDeTeste beatriz = pregao.conectar(dois, pregao.comprador("Beatriz"))) {
                    redis.stop();

                    long inicio = System.nanoTime();
                    antonio.lancar(pregao.leilao, Pregao.LOTE, "2800.00", "a-1");
                    beatriz.comSeq(2);
                    beatriz.lancar(pregao.leilao, Pregao.LOTE, "2850.00", "b-1");
                    antonio.comSeq(3);

                    assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(5));
                    assertThat(antonio.sequencias()).containsExactly(2L, 3L);
                }
            }
        }
    }
}
