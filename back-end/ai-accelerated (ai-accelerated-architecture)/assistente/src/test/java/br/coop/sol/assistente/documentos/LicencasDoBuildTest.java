package br.coop.sol.assistente.documentos;

import org.junit.jupiter.api.Test;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** The AI kit uses exactly the models whose licence was checked (section 15.4). */
class LicencasDoBuildTest {

    @Test
    void modelosDoEnvEstaoNoCatalogo() throws Exception {
        String licencas = Files.readString(Path.of("../docs/licencas.yaml"));
        assertThat(Files.readAllLines(Path.of("../.env.exemplo")))
                .filteredOn(linha -> linha.startsWith("MODELO_"))
                .hasSize(2)
                .allSatisfy(linha -> assertThat(licencas).contains(linha.substring(linha.indexOf('=') + 1)));
    }

    /** T12: the plugin that breaks the build on an unknown licence is configured to really break it. */
    @Test
    void t12PluginDeLicencasQuebraOBuild() throws Exception {
        var pom = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(Path.of("../pom.xml").toFile());

        assertThat(texto(pom.getElementsByTagName("failOnBlacklist"))).isEqualTo("true");
        assertThat(texto(pom.getElementsByTagName("failOnMissing"))).isEqualTo("true");
        assertThat(pom.getElementsByTagName("includedLicense").getLength()).isPositive();
    }

    private static String texto(NodeList elementos) {
        return elementos.getLength() == 0 ? "" : elementos.item(0).getTextContent().strip();
    }
}
