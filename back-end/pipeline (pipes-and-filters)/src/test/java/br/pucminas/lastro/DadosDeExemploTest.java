package br.pucminas.lastro;

import br.pucminas.lastro.aplicacao.ImportacaoService;
import br.pucminas.lastro.dominio.Importacao;
import br.pucminas.lastro.dominio.ResumoImportacao;
import br.pucminas.lastro.dominio.StatusImportacao;
import br.pucminas.lastro.persistencia.ImportacaoRepository;
import br.pucminas.lastro.persistencia.RegraCategorizacaoRepository;
import br.pucminas.lastro.persistencia.TituloRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** The dev sample data plus the example file in exemplos/ reproduce section 14 (README quick start). */
@SpringBootTest
@ActiveProfiles({"dev", "test"})
class DadosDeExemploTest {

    @Autowired
    ImportacaoService importacoes;
    @Autowired
    ImportacaoRepository importacaoRepository;
    @Autowired
    TituloRepository titulos;
    @Autowired
    RegraCategorizacaoRepository regras;

    @Test
    void oExtratoDeExemploReproduzASecao14() throws IOException, InterruptedException {
        assertThat(titulos.count()).isEqualTo(6);
        assertThat(regras.count()).isEqualTo(5);

        for (String arquivo : new String[]{"extrato-2026-11-09-a-13.ofx", "extrato-2026-11-09-a-13.csv"}) {
            byte[] conteudo = Files.readAllBytes(Path.of("exemplos", arquivo));
            Importacao importacao = aguardarFim(importacoes.receber(1, arquivo, conteudo).getId());

            ResumoImportacao resumo = importacao.getResumo();
            assertThat(importacao.getStatus()).isEqualTo(StatusImportacao.CONCLUIDA);
            assertThat(resumo.lidos()).isEqualTo(8);
            assertThat(resumo.quarentena()).isEqualTo(1);
            if (arquivo.endsWith(".ofx")) {
                assertThat(resumo.conciliadosAutomaticamente()).isEqualTo(4);
            } else {
                // The CSV has no FITID, so the same entries get new keys; the bills are already settled.
                assertThat(resumo.conciliadosAutomaticamente()).isZero();
            }
        }
    }

    private Importacao aguardarFim(long id) throws InterruptedException {
        Instant limite = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(limite)) {
            Importacao importacao = importacaoRepository.findById(id).orElseThrow();
            if (importacao.getStatus() == StatusImportacao.CONCLUIDA || importacao.getStatus() == StatusImportacao.FALHOU) {
                return importacao;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("A importação %d não terminou".formatted(id));
    }
}
