package br.pucminas.despacha.app.arquitetura;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Section 18.3: a dependency that breaks the microkernel fails the build. */
@AnalyzeClasses(packages = "br.pucminas.despacha", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaMicrokernelTest {

    @ArchTest
    static final ArchRule nucleoNaoConhecePlugins = RegrasDoMicrokernel.NUCLEO_NAO_CONHECE_PLUGINS;

    @ArchTest
    static final ArchRule nucleoSoConheceOContrato = RegrasDoMicrokernel.NUCLEO_SO_CONHECE_O_CONTRATO;

    @ArchTest
    static final ArchRule spiIsolado = RegrasDoMicrokernel.SPI_ISOLADO;

    @ArchTest
    static final ArchRule pluginsSoConhecemOContrato = RegrasDoMicrokernel.PLUGINS_SO_CONHECEM_O_CONTRATO;

    @ArchTest
    static final ArchRule pluginsNaoSeConhecem = RegrasDoMicrokernel.PLUGINS_NAO_SE_CONHECEM;

    @ArchTest
    static final ArchRule appNaoConhecePlugins = RegrasDoMicrokernel.APP_NAO_CONHECE_PLUGINS;
}
