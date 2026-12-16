package br.pucminas.bloco.aplicacao;

import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.Map;

/**
 * Command line mode (section 19.4): the same artifact and the same use cases, without web server or scheduler.
 * It runs one command and ends with the command's exit code.
 */
@SpringBootApplication(scanBasePackages = {
        "br.pucminas.bloco.aplicacao.config",
        "br.pucminas.bloco.aplicacao.cli",
        "br.pucminas.bloco.adaptadores"})
public class BlocoCliApplication {

    public static void main(String[] args) {
        SpringApplication aplicacao = new SpringApplication(BlocoCliApplication.class);
        aplicacao.setWebApplicationType(WebApplicationType.NONE);
        aplicacao.setBannerMode(Banner.Mode.OFF);
        aplicacao.setDefaultProperties(Map.of("logging.config", "classpath:logback-cli.xml"));
        System.exit(SpringApplication.exit(aplicacao.run(args)));
    }
}
