package br.pucminas.lastro;

import br.pucminas.lastro.aplicacao.ImportacaoService;
import br.pucminas.lastro.dominio.ContaBancaria;
import br.pucminas.lastro.dominio.Contato;
import br.pucminas.lastro.dominio.Importacao;
import br.pucminas.lastro.dominio.StatusImportacao;
import br.pucminas.lastro.dominio.TipoContato;
import br.pucminas.lastro.dominio.TipoTitulo;
import br.pucminas.lastro.dominio.Titulo;
import br.pucminas.lastro.persistencia.ContaBancariaRepository;
import br.pucminas.lastro.persistencia.ContatoRepository;
import br.pucminas.lastro.persistencia.ImportacaoRepository;
import br.pucminas.lastro.persistencia.LancamentoRepository;
import br.pucminas.lastro.persistencia.TituloRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Performance scenario of section 6.1: 10,000 entries against 2,000 open bills, local, with H2. */
@SpringBootTest
@ActiveProfiles("test")
class CargaIntegracaoTest {

    private static final int LANCAMENTOS = 10_000;
    private static final int TITULOS = 2_000;
    private static final LocalDate INICIO = LocalDate.of(2026, 11, 1);

    @Autowired
    ImportacaoService importacoes;
    @Autowired
    ImportacaoRepository importacaoRepository;
    @Autowired
    ContaBancariaRepository contas;
    @Autowired
    ContatoRepository contatos;
    @Autowired
    TituloRepository titulos;
    @Autowired
    LancamentoRepository lancamentos;
    @Autowired
    JdbcTemplate jdbc;

    private ContaBancaria conta;

    @BeforeEach
    void cadastrarDoisMilTitulos() {
        BancoDeTeste.limpar(jdbc);
        conta = contas.save(new ContaBancaria("Carga", "999", "0001", "12345-6", null));
        List<Contato> clientes = contatos.saveAll(IntStream.rangeClosed(1, 50)
                .mapToObj(n -> new Contato("Cliente " + n, TipoContato.CLIENTE, List.of("CLIENTE " + n + " LTDA")))
                .toList());
        titulos.saveAll(IntStream.rangeClosed(1, TITULOS)
                .mapToObj(n -> new Titulo(clientes.get(n % 50), TipoTitulo.RECEBER, "NF " + n, "Receita de vendas",
                        valor(n), INICIO.plusDays(n % 28)))
                .toList());
    }

    @Test
    void dezMilLancamentosConcluemEmAteDezSegundos() throws InterruptedException { // T23
        byte[] extrato = ofxComDezMilLancamentos();

        Instant envio = Instant.now();
        Importacao importacao = importacoes.receber(conta.getId(), "carga.ofx", extrato);
        Importacao concluida = aguardarFim(importacao.getId(), Duration.ofSeconds(10));
        Duration duracao = Duration.between(envio, Instant.now());

        assertThat(concluida.getStatus()).isEqualTo(StatusImportacao.CONCLUIDA);
        assertThat(duracao).isLessThanOrEqualTo(Duration.ofSeconds(10));
        assertThat(concluida.getResumo().lidos()).isEqualTo(LANCAMENTOS);
        assertThat(concluida.getResumo().conciliadosAutomaticamente()).isEqualTo(TITULOS);
        assertThat(lancamentos.countByImportacaoId(importacao.getId())).isEqualTo(LANCAMENTOS);
    }

    /** The first 2,000 entries pay one bill each and name the customer; the rest match nothing. */
    private static byte[] ofxComDezMilLancamentos() {
        StringBuilder ofx = new StringBuilder("""
                OFXHEADER:100
                DATA:OFXSGML
                VERSION:102
                CHARSET:1252

                <OFX><BANKMSGSRSV1><STMTTRNRS><STMTRS>
                <BANKACCTFROM><BANKID>999<BRANCHID>0001<ACCTID>12345-6<ACCTTYPE>CHECKING</BANKACCTFROM>
                <BANKTRANLIST><DTSTART>20261101<DTEND>20261130
                """);
        for (int n = 1; n <= LANCAMENTOS; n++) {
            boolean pagaUmTitulo = n <= TITULOS;
            String valor = pagaUmTitulo ? valor(n).toPlainString() : "-" + n + ".01";
            String historico = pagaUmTitulo ? "PIX RECEBIDO CLIENTE " + (n % 50 + 1) + " LTDA" : "COMPRA " + n;
            ofx.append("<STMTTRN><TRNTYPE>OTHER<DTPOSTED>").append(data(n)).append("<TRNAMT>").append(valor)
                    .append("<FITID>C").append(n).append("<MEMO>").append(historico).append("</STMTTRN>\n");
        }
        ofx.append("</BANKTRANLIST></STMTRS></STMTTRNRS></BANKMSGSRSV1></OFX>");
        return ofx.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    /** Unique amounts, so each entry has exactly one candidate. */
    private static BigDecimal valor(int n) {
        return new BigDecimal(100 + n).add(new BigDecimal("0.25"));
    }

    private static String data(int n) {
        return INICIO.plusDays(n % 28).toString().replace("-", "");
    }

    private Importacao aguardarFim(long id, Duration prazo) throws InterruptedException {
        Instant limite = Instant.now().plus(prazo).plusSeconds(5);
        while (Instant.now().isBefore(limite)) {
            Importacao importacao = importacaoRepository.findById(id).orElseThrow();
            if (importacao.getStatus() == StatusImportacao.CONCLUIDA || importacao.getStatus() == StatusImportacao.FALHOU) {
                return importacao;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("A importação %d não terminou".formatted(id));
    }
}
