package br.pucminas.martelo.tempo_real.ws;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

import br.pucminas.martelo.tempo_real.PropriedadesTempoReal;

@Configuration
@EnableWebSocket
class ConfiguracaoWebSocket implements WebSocketConfigurer {

    private final ManipuladorMensagens manipulador;
    private final InterceptorHandshake interceptor;
    private final PropriedadesTempoReal propriedades;

    ConfiguracaoWebSocket(ManipuladorMensagens manipulador, InterceptorHandshake interceptor,
                          PropriedadesTempoReal propriedades) {
        this.manipulador = manipulador;
        this.interceptor = interceptor;
        this.propriedades = propriedades;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registro) {
        registro.addHandler(manipulador, "/ws").addInterceptors(interceptor)
                .setAllowedOrigins(propriedades.origens().toArray(String[]::new));
    }

    /** A bigger message closes the connection with 1009. */
    @Bean
    ServletServerContainerFactoryBean limitesDoContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(propriedades.mensagemMaxima());
        container.setMaxBinaryMessageBufferSize(propriedades.mensagemMaxima());
        return container;
    }
}
