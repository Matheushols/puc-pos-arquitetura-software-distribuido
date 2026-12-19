package br.pucminas.martelo.tempo_real.distribuicao;

import org.springframework.boot.autoconfigure.data.redis.LettuceClientOptionsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.lettuce.core.ClientOptions.DisconnectedBehavior;

@Configuration
class ConfiguracaoDoRedis {

    /** Without Redis each command fails at once. Waiting for the timeout would hold every bid for a second. */
    @Bean
    LettuceClientOptionsBuilderCustomizer semFilaQuandoDesconectado() {
        return opcoes -> opcoes.disconnectedBehavior(DisconnectedBehavior.REJECT_COMMANDS);
    }
}
