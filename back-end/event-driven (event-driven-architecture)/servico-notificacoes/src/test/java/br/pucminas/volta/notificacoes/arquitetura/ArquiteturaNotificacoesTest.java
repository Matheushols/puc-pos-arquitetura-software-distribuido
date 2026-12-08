package br.pucminas.volta.notificacoes.arquitetura;

import br.pucminas.volta.testes.RegrasDeArquitetura;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** T31. */
@AnalyzeClasses(packages = "br.pucminas.volta", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquiteturaNotificacoesTest {

    @ArchTest
    static final ArchRule isolado = RegrasDeArquitetura.naoDependeDeOutroServico("notificacoes");

    @ArchTest
    static final ArchRule dominio = RegrasDeArquitetura.dominioSemInfraestrutura("notificacoes");
}
