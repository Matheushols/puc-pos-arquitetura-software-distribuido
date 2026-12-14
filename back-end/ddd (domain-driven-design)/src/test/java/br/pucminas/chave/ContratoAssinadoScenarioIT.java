package br.pucminas.chave;

import br.pucminas.chave.anuncios.aplicacao.GestaoDeAnuncios;
import br.pucminas.chave.anuncios.dominio.Anuncios;
import br.pucminas.chave.anuncios.dominio.Caracteristicas;
import br.pucminas.chave.anuncios.dominio.StatusAnuncio;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.Endereco;
import br.pucminas.chave.financeiro.dominio.ContasCaucao;
import br.pucminas.chave.financeiro.dominio.ContratosFinanceiros;
import br.pucminas.chave.linguagem.locacao.ContratoAssinado;
import br.pucminas.chave.vistorias.dominio.TipoVistoria;
import br.pucminas.chave.vistorias.dominio.Vistoria;
import br.pucminas.chave.vistorias.dominio.Vistorias;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.modulith.test.EnableScenarios;
import org.springframework.modulith.test.Scenario;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** T19: one event, three contexts reacting, each in its own transaction. */
@EnableScenarios
class ContratoAssinadoScenarioIT extends TesteDeIntegracao {

    @Autowired
    private GestaoDeAnuncios gestaoDeAnuncios;

    @Autowired
    private Anuncios anuncios;

    @Autowired
    private ContratosFinanceiros contratosFinanceiros;

    @Autowired
    private ContasCaucao contasCaucao;

    @Autowired
    private Vistorias vistorias;

    record Efeitos(boolean anuncioAlugado, boolean projecaoCriada, boolean caucaoAberta,
                   Optional<Vistoria> vistoriaDeEntrada) {

        boolean todos() {
            return anuncioAlugado && projecaoCriada && caucaoAberta && vistoriaDeEntrada.isPresent();
        }
    }

    @Test
    void t19ContratoAssinadoChegaAAnunciosFinanceiroEVistorias(Scenario scenario) {
        var anuncio = gestaoDeAnuncios.publicar(Pessoas.ANTONIO,
                new Endereco("Rua Pernambuco, 1000, apto 302", "Funcionários", "Belo Horizonte"),
                new Caracteristicas(2, new BigDecimal("68")), Dinheiro.de("2950.00"));
        ContratoAssinado assinado = ContratoAssinadoDoExemplo.para(anuncio.id());

        scenario.publish(assinado)
                .andWaitForStateChange(() -> efeitosDe(assinado), Efeitos::todos)
                .andVerify(efeitos -> {
                    assertThat(efeitos.vistoriaDeEntrada()).hasValueSatisfying(vistoria ->
                            assertThat(vistoria.agendadaPara()).isEqualTo(LocalDate.of(2027, 1, 14)));
                    assertThat(contasCaucao.porId(assinado.contratoId()).orElseThrow().depositado())
                            .isEqualTo(Dinheiro.de("5600.00"));
                });
    }

    private Efeitos efeitosDe(ContratoAssinado assinado) {
        return new Efeitos(
                anuncios.porId(assinado.anuncioId()).map(a -> a.status() == StatusAnuncio.ALUGADO).orElse(false),
                contratosFinanceiros.porId(assinado.contratoId()).isPresent(),
                contasCaucao.porId(assinado.contratoId()).isPresent(),
                vistorias.doContrato(assinado.contratoId(), TipoVistoria.ENTRADA));
    }
}
