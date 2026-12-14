package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.Pessoas;
import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.Cpf;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.Periodo;
import br.pucminas.chave.locacao.dominio.analise.AnaliseInquilino;
import br.pucminas.chave.locacao.dominio.analise.AnalisePendente;
import br.pucminas.chave.locacao.dominio.analise.PoliticaAnaliseInquilino;
import br.pucminas.chave.locacao.dominio.analise.Renda;
import br.pucminas.chave.locacao.dominio.analise.TitularDaRenda;
import br.pucminas.chave.locacao.dominio.anuncio.AnuncioOfertado;
import br.pucminas.chave.locacao.dominio.proposta.Lado;
import br.pucminas.chave.locacao.dominio.proposta.Proposta;
import br.pucminas.chave.locacao.dominio.proposta.PropostaNaoAceita;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FabricaContratoTest {

    private static final Instant AGORA = Instant.parse("2027-01-06T12:00:00Z");
    private static final Periodo VIGENCIA = Periodo.deMeses(LocalDate.of(2027, 1, 15), 30);

    private final FabricaContrato fabrica = new FabricaContrato(3, new MultaRescisoriaPactuada(3),
            new EncargosPactuados(BigDecimal.TEN, BigDecimal.ONE));

    private Proposta propostaAceita() {
        var anuncio = new AnuncioOfertado(AnuncioId.novo(), Pessoas.ANTONIO, Dinheiro.de("2950.00"), true);
        Proposta proposta = Proposta.abrir(anuncio, Pessoas.CARLA, Dinheiro.de("2800.00"), LocalDate.of(2027, 1, 15),
                AGORA.minusSeconds(3600));
        proposta.aceitar(Lado.PROPRIETARIO, AGORA.minusSeconds(60));
        return proposta;
    }

    private AnaliseInquilino analiseDe(Proposta proposta) {
        return new PoliticaAnaliseInquilino(3).analisar(proposta.id(), Dinheiro.de("2800.00"),
                List.of(new Renda(TitularDaRenda.INQUILINO, new Cpf("529.982.247-25"), Dinheiro.de("9500.00"))),
                Pessoas.CARLA, AGORA);
    }

    private Contrato contratoCom(Garantia garantia) {
        Proposta proposta = propostaAceita();
        return fabrica.aPartirDe(proposta, analiseDe(proposta), garantia, VIGENCIA, IndiceReajuste.IPCA, 10, AGORA);
    }

    @Test
    void contratoDoExemploNasceAguardandoAsDuasAssinaturas() {
        Contrato contrato = contratoCom(new Caucao(Dinheiro.de("5600.00")));

        assertThat(contrato.status()).isEqualTo(StatusContrato.AGUARDANDO_ASSINATURA);
        assertThat(contrato.aluguelVigente()).isEqualTo(Dinheiro.de("2800.00"));
        assertThat(contrato.assinaturasPendentes()).containsExactlyInAnyOrder(Signatario.PROPRIETARIO,
                Signatario.INQUILINO);
        assertThat(contrato.multa().alugueis()).isEqualTo(3);
    }

    @Test
    void caucaoDeTresAlugueisExatosEhAceita() {
        assertThat(contratoCom(new Caucao(Dinheiro.de("8400.00"))).garantia()).isInstanceOf(Caucao.class);
    }

    @Test
    void t05CaucaoUmCentavoAcimaDeTresAlugueisEhRecusada() {
        assertThatThrownBy(() -> contratoCom(new Caucao(Dinheiro.de("8400.01"))))
                .isInstanceOf(CaucaoAcimaDoLimite.class);
    }

    @Test
    void t06ContratoSoTemLugarParaUmaGarantia() {
        // "Duas garantias" does not compile: the lease has one field of the sealed type Garantia, and no
        // collection that could hold a second one. This test keeps it that way.
        Field[] campos = Contrato.class.getDeclaredFields();

        assertThat(Arrays.stream(campos).filter(c -> c.getType() == Garantia.class)).hasSize(1);
        assertThat(Arrays.stream(campos).filter(c -> Collection.class.isAssignableFrom(c.getType()))
                .map(Field::getGenericType).map(Object::toString)).noneMatch(tipo -> tipo.contains("Garantia"));
        assertThat(Garantia.class.isSealed()).isTrue();
    }

    @Test
    void fiancaExigeAssinaturaDoFiador() {
        Contrato contrato = contratoCom(new Fianca(new Cpf("111.444.777-35"), Dinheiro.de("12000.00")));

        assertThat(contrato.assinaturasPendentes()).contains(Signatario.FIADOR);
    }

    @Test
    void semPropostaAceitaNaoHaContrato() {
        var anuncio = new AnuncioOfertado(AnuncioId.novo(), Pessoas.ANTONIO, Dinheiro.de("2950.00"), true);
        Proposta emNegociacao = Proposta.abrir(anuncio, Pessoas.CARLA, Dinheiro.de("2800.00"),
                LocalDate.of(2027, 1, 15), AGORA);

        assertThatThrownBy(() -> fabrica.aPartirDe(emNegociacao, null, new Caucao(Dinheiro.de("5600.00")), VIGENCIA,
                IndiceReajuste.IPCA, 10, AGORA)).isInstanceOf(PropostaNaoAceita.class);
    }

    @Test
    void semAnaliseNaoHaContrato() {
        assertThatThrownBy(() -> fabrica.aPartirDe(propostaAceita(), null, new Caucao(Dinheiro.de("5600.00")),
                VIGENCIA, IndiceReajuste.IPCA, 10, AGORA)).isInstanceOf(AnalisePendente.class);
    }
}
