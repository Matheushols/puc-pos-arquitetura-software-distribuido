package br.pucminas.aval.contratos.arquitetura;

import br.pucminas.aval.testes.RegrasDosServicos;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "br.pucminas.aval.contratos", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaTest {

    @ArchTest
    static final ArchRule naoConheceOTemporal = RegrasDosServicos.naoConheceOTemporal();

    @ArchTest
    static final ArchRule naoUsaOutroServico = RegrasDosServicos.naoUsaCodigoDeOutroServico("contratos");

    @ArchTest
    static final ArchRule naoChamaOutroServico = RegrasDosServicos.naoChamaOutroServico();
}
