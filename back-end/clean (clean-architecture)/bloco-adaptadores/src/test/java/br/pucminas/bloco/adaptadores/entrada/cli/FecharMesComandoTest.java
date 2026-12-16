package br.pucminas.bloco.adaptadores.entrada.cli;

import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FecharMesComandoTest {

    private final Terminal terminal = new Terminal(new Cenario());

    @Test
    void imprimeOFechamentoDaSecao15() {
        int codigo = terminal.comToken("fechar-mes", "--condominio", "ipe", "--competencia", "2026-12");

        assertThat(codigo).isZero();
        assertThat(terminal.saida.toString().replace("\r\n", "\n")).isEqualTo("""
                Edifício Ipê Amarelo — competência 12/2026 FECHADA

                  Despesas ordinárias ........  R$ 18.600,00
                  Fundo de reserva (10%) .....  R$  1.860,00
                  Total rateado ..............  R$ 20.460,00
                  Sobra creditada ao fundo ...  R$      0,12

                  Unidades           Fração   Cota
                  20 × tipo          1/28     R$   730,72
                   4 × cobertura     2/28     R$ 1.461,43
                """);
    }

    @Test
    void competenciaJaFechadaSaiComCodigo2() {
        terminal.comToken("fechar-mes", "--condominio", "ipe", "--competencia", "2026-12");

        int codigo = terminal.comToken("fechar-mes", "--condominio", "ipe", "--competencia", "2026-12");

        assertThat(codigo).isEqualTo(2);
        assertThat(terminal.erros.toString()).contains("Competência 12/2026 já está fechada");
    }

    @Test
    void semTokenNaoExecuta() {
        int codigo = terminal.executar("fechar-mes", "--condominio", "ipe", "--competencia", "2026-12",
                "--token", "");

        assertThat(codigo).isEqualTo(1);
        assertThat(terminal.erros.toString()).contains("BLOCO_TOKEN_SINDICO");
    }

    @Test
    void competenciaMalEscritaEhErroDeFormato() {
        int codigo = terminal.comToken("fechar-mes", "--condominio", "ipe", "--competencia", "dezembro");

        assertThat(codigo).isEqualTo(1);
        assertThat(terminal.erros.toString()).contains("competência inválida");
    }

    @Test
    void inadimplentesEmCsv() {
        terminal.comToken("fechar-mes", "--condominio", "ipe", "--competencia", "2026-12");

        int codigo = terminal.comToken("inadimplentes", "--condominio", "ipe", "--formato", "csv");

        assertThat(codigo).isZero();
        assertThat(terminal.saida.toString()).startsWith("unidade;cobrancas_vencidas;desde;");
    }
}
