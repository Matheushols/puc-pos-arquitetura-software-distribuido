package br.pucminas.aval.orquestrador.arquitetura;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.lang.ArchRule;

import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Section 12, rules 3 and 4: the flow is deterministic and holds no credit rule. */
final class RegrasDoFluxo {

    /** Sources of time, randomness and waiting that would differ between the first run and a replay. */
    private static final Set<String> CHAMADAS_PROIBIDAS = Set.of(
            "java.time.LocalDate.now", "java.time.LocalDateTime.now", "java.time.Instant.now",
            "java.time.ZonedDateTime.now", "java.time.OffsetDateTime.now", "java.time.Clock.systemUTC",
            "java.lang.System.currentTimeMillis", "java.lang.System.nanoTime", "java.util.UUID.randomUUID",
            "java.lang.Thread.sleep", "java.lang.Math.random");

    private RegrasDoFluxo() {
    }

    static ArchRule deterministico() {
        return noClasses().should().callMethodWhere(new DescribedPredicate<>("relógio, sorteio ou espera do sistema") {
                    @Override
                    public boolean test(JavaMethodCall chamada) {
                        return CHAMADAS_PROIBIDAS.contains(chamada.getTargetOwner().getName() + "." + chamada.getName());
                    }
                })
                .orShould().dependOnClassesThat().resideInAnyPackage("java.net..", "java.util.random..",
                        "org.springframework..", "..atividades.http..")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("java.util.Random")
                .because("o fluxo precisa ser determinístico para o replay (seção 9.2): tempo vem de Workflow e "
                        + "tudo o que toca o mundo de fora é uma atividade");
    }

    static ArchRule semRegraDeCredito() {
        return noClasses().should().dependOnClassesThat().resideInAnyPackage("br.pucminas.aval.credito..",
                        "br.pucminas.aval.simulador..", "br.pucminas.aval.contratos..")
                .because("a política, os cálculos e o contrato ficam nos serviços (seção 7.2)");
    }
}
