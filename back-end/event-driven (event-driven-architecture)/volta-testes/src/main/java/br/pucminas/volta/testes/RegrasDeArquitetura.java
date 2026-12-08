package br.pucminas.volta.testes;

import com.tngtech.archunit.lang.ArchRule;

import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Section 13: a service never depends on another service, and its domain does not know HTTP, Kafka or the outbox.
 * Each service checks these rules on its own classes (T31).
 */
public final class RegrasDeArquitetura {

    private static final List<String> SERVICOS =
            List.of("compras", "antifraude", "cashback", "carteira", "engajamento", "notificacoes");

    private RegrasDeArquitetura() {
    }

    public static ArchRule naoDependeDeOutroServico(String servico) {
        String[] outros = SERVICOS.stream()
                .filter(nome -> !nome.equals(servico))
                .map(nome -> "br.pucminas.volta." + nome + "..")
                .toArray(String[]::new);
        return noClasses().that().resideInAPackage("br.pucminas.volta." + servico + "..")
                .should().dependOnClassesThat().resideInAnyPackage(outros)
                .because("serviços só se falam por eventos (seção 8.1)");
    }

    public static ArchRule dominioSemInfraestrutura(String servico) {
        return noClasses().that().resideInAPackage("br.pucminas.volta." + servico + ".dominio..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework.web..", "org.springframework.kafka..", "org.apache.kafka..",
                        "br.pucminas.volta.mensageria..", "br.pucminas.volta." + servico + ".api..",
                        "br.pucminas.volta." + servico + ".persistencia..")
                .because("as regras do domínio são testadas sem Spring, Kafka nem Redis (seção 19.1)");
    }
}
