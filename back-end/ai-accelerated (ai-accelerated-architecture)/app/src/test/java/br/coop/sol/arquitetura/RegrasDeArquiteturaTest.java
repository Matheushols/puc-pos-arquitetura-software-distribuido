package br.coop.sol.arquitetura;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 12: decisions of the ADRs that the build checks every time. */
class RegrasDeArquiteturaTest {

    private static final Path FONTES = Path.of("src/main/java/br/coop/sol");
    private static final Path FUNCOES_DO_CALCULO = Path.of("src/main/resources/db/migration/V6__regras_do_calculo.sql");

    private final JavaClasses producao = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages("br.coop.sol");

    @ParameterizedTest
    @ValueSource(strings = {"adesao", "rateio", "geracao", "compensacao"})
    void repositoriosSoSaoUsadosNoProprioModulo(String modulo) {
        repositoriosSoEm(modulo).check(producao);
    }

    /** T11 again, now for the ArchUnit rule: a test that never fails proves nothing. */
    @Test
    void t11RegraDosRepositoriosPegaAViolacao() {
        JavaClasses comViolacao = new ClassFileImporter().importPackages("br.coop.sol");

        assertThatThrownBy(() -> repositoriosSoEm("compensacao").check(comViolacao))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("RateioLendoCompensacao");
    }

    /** The same decision seen from the SQL, where ArchUnit does not look. */
    @ParameterizedTest
    @ValueSource(strings = {"adesao", "rateio", "geracao", "compensacao"})
    void nenhumModuloConsultaTabelaDeOutro(String modulo) {
        String outros = Stream.of("adesao", "rateio", "geracao", "compensacao")
                .filter(outro -> !outro.equals(modulo)).reduce((a, b) -> a + "|" + b).orElseThrow();
        Pattern tabelaAlheia = Pattern.compile("(?i)\\b(FROM|JOIN|INTO|UPDATE|SELECT)\\s+(" + outros + ")\\.");

        assertThat(codigo(FONTES.resolve(modulo))).allSatisfy(arquivo ->
                assertThat(ler(arquivo)).as(arquivo.toString()).doesNotContainPattern(tabelaAlheia));
    }

    /** ADR-SOL-05: only static constants. A local variable of a calculation is not a rate written in the code. */
    @Test
    void regrasNaoTemTarifaComoConstante() {
        noFields().that().areDeclaredInClassesThat().resideInAPackage("..compensacao..")
                .and().areStatic()
                .should().haveRawType(BigDecimal.class)
                .because("ADR-SOL-05: tarifas e percentuais são dados por vigência")
                .check(producao);
    }

    /** ADR-SOL-05: neither as a literal in the middle of a method or of a SQL function. */
    @Test
    void calculoNaoTemPercentualEscrito() {
        Pattern taxaEscrita = Pattern.compile("(?<![\\w.])(0\\.(15|85|75|95|30|3|725|225)|0?\\.85|75|85)(?![\\w.])");

        assertThat(Stream.concat(codigo(FONTES.resolve("compensacao")).stream(), Stream.of(FUNCOES_DO_CALCULO)))
                .allSatisfy(arquivo -> assertThat(semComentarios(ler(arquivo))).as(arquivo.toString())
                        .doesNotContainPattern(taxaEscrita));
    }

    private static ArchRule repositoriosSoEm(String modulo) {
        String pacote = "br.coop.sol." + modulo + "..";
        return classes().that().resideInAPackage(pacote).and().areAnnotatedWith(Repository.class)
                .should().onlyBeAccessed().byClassesThat().resideInAPackage(pacote)
                .because("ADR-SOL-01: módulos não acessam dados de outros módulos");
    }

    private static List<Path> codigo(Path pasta) {
        try (Stream<Path> arquivos = Files.walk(pasta)) {
            return arquivos.filter(arquivo -> arquivo.toString().endsWith(".java")).toList();
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }

    private static String ler(Path arquivo) {
        try {
            return Files.readString(arquivo);
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }

    private static String semComentarios(String codigo) {
        return codigo.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)(//|--).*$", "");
    }
}
