package br.pucminas.aval.testes;

import br.pucminas.aval.comum.http.ClienteInterno;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Section 12, rules 1 and 2, for the services that must stay reusable by other processes (T22). */
public final class RegrasDosServicos {

    private static final String[] SERVICOS = {"clientes", "credito", "contratos", "pagamentos", "simulador", "infra",
            "solicitacoes", "orquestrador", "entrada"};

    private RegrasDosServicos() {
    }

    /** A reusable service does not know it is orchestrated. */
    public static ArchRule naoConheceOTemporal() {
        return noClasses().should().dependOnClassesThat().resideInAPackage("io.temporal..")
                .because("os serviços corporativos não sabem que são orquestrados (seção 12, regra 2)");
    }

    /** No code of another service, of the orchestrator or of the business service. */
    public static ArchRule naoUsaCodigoDeOutroServico(String proprio) {
        String[] outros = java.util.Arrays.stream(SERVICOS)
                .filter(servico -> !servico.equals(proprio))
                .map(servico -> "br.pucminas.aval." + servico + "..")
                .toArray(String[]::new);
        return noClasses().should().dependOnClassesThat().resideInAnyPackage(outros)
                .because("nenhum serviço corporativo depende de outro (seção 12, regra 1)");
    }

    /**
     * The client of internal routes only serves to report a fact back to whoever started the process (package
     * "aviso"). Anything else using it would be a reusable service calling another one: only the orchestrator combines
     * services (section 8.1).
     */
    public static ArchRule naoChamaOutroServico() {
        return noClasses().that().resideOutsideOfPackage("..aviso..")
                .should().dependOnClassesThat().areAssignableTo(ClienteInterno.class)
                .because("quem combina os serviços é sempre o orquestrador (seção 8.1)");
    }
}
