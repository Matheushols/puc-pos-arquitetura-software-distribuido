package br.pucminas.plantao;

import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.Push;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Section 10.3: server push is switched on for the whole application. Vaadin keeps a WebSocket open to every
 * screen and falls back to long polling by itself when a proxy blocks it.
 */
@Push
@SpringBootApplication
@ConfigurationPropertiesScan
public class PlantaoApplication implements AppShellConfigurator {

    public static void main(String[] args) {
        SpringApplication.run(PlantaoApplication.class, args);
    }
}
