package br.pucminas.garagem.interacoes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import br.pucminas.garagem.interacoes.dominio.ModeracaoTexto;

@Configuration
class ConfiguracaoModeracao {

    @Bean
    ModeracaoTexto moderacaoTexto(@Value("classpath:moderacao/palavras-proibidas.txt") Resource lista)
            throws IOException {
        return new ModeracaoTexto(lista.getContentAsString(StandardCharsets.UTF_8).lines()
                .map(String::strip).filter(linha -> !linha.isEmpty() && !linha.startsWith("#"))
                .collect(Collectors.toSet()));
    }
}
