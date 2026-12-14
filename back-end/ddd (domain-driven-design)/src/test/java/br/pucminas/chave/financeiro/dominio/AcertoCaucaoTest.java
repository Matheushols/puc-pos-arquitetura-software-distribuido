package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.Competencia;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.linguagem.vistorias.VistoriaDeSaidaConcluida.ReparoApurado;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AcertoCaucaoTest {

    private static final LocalDate VISTORIA = LocalDate.of(2028, 7, 15);

    private final CalculadoraAcertoCaucao calculadora = new CalculadoraAcertoCaucao();
    private final ContratoFinanceiro contrato = ContratoDoExemplo.projecaoComReajusteESaida();
    private final List<ReparoApurado> pintura = List.of(
            new ReparoApurado("pintura da parede do quarto", Dinheiro.de("450.00")));

    @Test
    void t16AcertoDoExemploDevolve31738() {
        Cobranca julho = Cobranca.doAluguel(contrato, Competencia.de("2028-07"));
        ContaCaucao conta = ContaCaucao.abrir(contrato.contratoId(), Dinheiro.de("5600.00"));

        AcertoCaucao acerto = conta.acertar(calculadora.debitos(contrato, List.of(julho), pintura, VISTORIA), VISTORIA);

        assertThat(acerto.debitos()).extracting(Debito::valor).containsExactly(Dinheiro.de("3511.20"),
                Dinheiro.de("1321.42"), Dinheiro.de("450.00"));
        assertThat(acerto.totalDebitos()).isEqualTo(Dinheiro.de("5282.62"));
        assertThat(acerto.aDevolver()).isEqualTo(Dinheiro.de("317.38"));
        assertThat(acerto.aCobrar()).isEqualTo(Dinheiro.ZERO);
    }

    @Test
    void t17DebitosMaioresQueACaucaoGeramCobrancaDaDiferenca() {
        Cobranca junho = Cobranca.doAluguel(contrato, Competencia.de("2028-06"));
        Cobranca julho = Cobranca.doAluguel(contrato, Competencia.de("2028-07"));
        ContaCaucao conta = ContaCaucao.abrir(contrato.contratoId(), Dinheiro.de("5600.00"));

        AcertoCaucao acerto = conta.acertar(calculadora.debitos(contrato, List.of(julho, junho), pintura, VISTORIA),
                VISTORIA);

        // June (2.926,00, due 2028-07-10) is 5 days late on the inspection day: 292,60 + 4,88.
        assertThat(acerto.totalDebitos()).isEqualTo(Dinheiro.de("8506.10"));
        assertThat(acerto.aDevolver()).isEqualTo(Dinheiro.ZERO);
        assertThat(acerto.aCobrar()).isEqualTo(Dinheiro.de("2906.10"));
    }

    @Test
    void acertoAconteceUmaVezSo() {
        ContaCaucao conta = ContaCaucao.abrir(contrato.contratoId(), Dinheiro.de("5600.00"));
        conta.acertar(List.of(), VISTORIA);

        assertThatThrownBy(() -> conta.acertar(List.of(), VISTORIA)).isInstanceOf(CaucaoJaAcertada.class);
    }
}
