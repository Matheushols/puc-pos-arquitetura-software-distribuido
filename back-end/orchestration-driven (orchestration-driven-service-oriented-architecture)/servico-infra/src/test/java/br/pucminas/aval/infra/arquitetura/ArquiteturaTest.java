package br.pucminas.aval.infra.arquitetura;

import br.pucminas.aval.testes.RegrasDosServicos;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "br.pucminas.aval.infra", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule naoConheceOTemporal = RegrasDosServicos.naoConheceOTemporal();

    @ArchTest
    static final ArchRule naoUsaOutroServico = RegrasDosServicos.naoUsaCodigoDeOutroServico("infra");

    @ArchTest
    static final ArchRule naoChamaOutroServico = RegrasDosServicos.naoChamaOutroServico();
}
