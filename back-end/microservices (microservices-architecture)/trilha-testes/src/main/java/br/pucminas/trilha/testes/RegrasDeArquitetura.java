package br.pucminas.trilha.testes;

import com.tngtech.archunit.lang.ArchRule;

import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Section 7.1: a service is a bounded context. It never uses another service's classes, and its domain does not know
 * HTTP, Kafka or the database, so its rules are tested without infrastructure.
 */
public final class RegrasDeArquitetura {

    private static final List<String> SERVICOS = List.of("catalogo", "busca", "assinaturas", "aprendizado",
            "avaliacoes", "repasses", "notificacoes");

    private RegrasDeArquitetura() {
    }

    public static ArchRule naoDependeDeOutroServico(String servico) {
        String[] outros = SERVICOS.stream()
                .filter(nome -> !nome.equals(servico))
                .map(nome -> "br.pucminas.trilha." + nome + "..")
                .toArray(String[]::new);
        return noClasses().that().resideInAPackage("br.pucminas.trilha." + servico + "..")
                .should().dependOnClassesThat().resideInAnyPackage(outros)
                .because("serviços só se conhecem pelos contratos de eventos e APIs (seção 14)");
    }

    public static ArchRule dominioSemInfraestrutura(String servico) {
        return noClasses().that().resideInAPackage("br.pucminas.trilha." + servico + ".dominio..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..", "org.apache.kafka..", "jakarta.persistence..",
                        "br.pucminas.trilha.plataforma.outbox..", "br.pucminas.trilha.plataforma.consumo..",
                        "br.pucminas.trilha." + servico + ".api..", "br.pucminas.trilha." + servico + ".persistencia..")
                .because("as regras de cada serviço são testadas sem Spring, Kafka nem banco (seção 20.1)");
    }
}
