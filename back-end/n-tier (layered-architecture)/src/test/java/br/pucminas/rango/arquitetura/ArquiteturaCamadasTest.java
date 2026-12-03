package br.pucminas.rango.arquitetura;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.web.bind.annotation.RestController;

import static com.tngtech.archunit.base.DescribedPredicate.describe;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Section 16.3: a dependency that breaks the layers fails the build. */
@AnalyzeClasses(packages = "br.pucminas.rango", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaCamadasTest {

    @ArchTest
    static final ArchRule camadasFechadas = RegrasDeArquitetura.CAMADAS_FECHADAS;

    @ArchTest
    static final ArchRule negocioNaoConheceHttp = noClasses()
            .that().resideInAPackage("br.pucminas.rango.business..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework.http..", "br.pucminas.rango.presentation..");

    @ArchTest
    static final ArchRule regrasSaoJavaPuro = noClasses()
            .that().resideInAPackage("br.pucminas.rango.business.regras..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "br.pucminas.rango.persistence..");

    @ArchTest
    static final ArchRule modeloNaoDependeDeNenhumaCamada = noClasses()
            .that().resideInAPackage("br.pucminas.rango.model..")
            .should().dependOnClassesThat().resideInAnyPackage("br.pucminas.rango.presentation..", "br.pucminas.rango.business..", "br.pucminas.rango.persistence..");

    @ArchTest
    static final ArchRule controllersNaoDevolvemEntidades = methods()
            .that().areDeclaredInClassesThat().areAnnotatedWith(RestController.class)
            .and().arePublic()
            .should().haveRawReturnType(describe("um tipo fora do pacote model",
                    tipo -> !tipo.getPackageName().endsWith(".model")));
}
