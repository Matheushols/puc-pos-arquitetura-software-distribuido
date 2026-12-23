package br.coop.sol.compensacao.regras;

import br.coop.sol.plataforma.erros.RegraViolada;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The monthly file of the distributor. Its own totals are checked here, so a truncated download is refused:
 * <pre>
 * COMPENSACAO;Norte Energia;2027-04
 * UC;UC-0001-EXEMPLO;120.45;0.00
 * TOTAL;1;120.45
 * </pre>
 * Each unit line has the kWh compensated in the month and the credit left for the next ones.
 */
public record RelatorioDeCompensacao(String distribuidora, YearMonth mes, List<Linha> linhas) {

    private static final int CASAS_DO_KWH = 2;

    public record Linha(String numeroUc, BigDecimal compensadoKwh, BigDecimal saldoKwh) {
    }

    public static RelatorioDeCompensacao ler(String conteudo) {
        List<String> linhas = conteudo.lines().filter(linha -> !linha.isBlank()).toList();
        if (linhas.size() < 2) {
            throw invalido(1, "o arquivo precisa de cabeçalho e total");
        }
        String[] cabecalho = campos(linhas.getFirst(), "COMPENSACAO", 3, 1);
        List<Linha> unidades = new ArrayList<>(linhas.size());
        Set<String> vistas = new HashSet<>();
        for (int i = 1; i < linhas.size() - 1; i++) {
            Linha unidade = unidade(linhas.get(i), i + 1);
            if (!vistas.add(unidade.numeroUc())) {
                throw invalido(i + 1, "a unidade " + unidade.numeroUc() + " está repetida");
            }
            unidades.add(unidade);
        }
        conferirTotal(campos(linhas.getLast(), "TOTAL", 3, linhas.size()), unidades, linhas.size());
        return new RelatorioDeCompensacao(cabecalho[1].strip(), mes(cabecalho[2]), List.copyOf(unidades));
    }

    private static Linha unidade(String linha, int numero) {
        String[] campos = campos(linha, "UC", 4, numero);
        return new Linha(campos[1].strip(), kwh(campos[2], numero), kwh(campos[3], numero));
    }

    private static void conferirTotal(String[] total, List<Linha> unidades, int numero) {
        BigDecimal soma = unidades.stream().map(Linha::compensadoKwh).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (!total[1].strip().equals(String.valueOf(unidades.size())) || kwh(total[2], numero).compareTo(soma) != 0) {
            throw invalido(numero, "os totais não conferem com as linhas: são " + unidades.size() + " unidades e "
                    + soma.toPlainString() + " kWh");
        }
    }

    private static String[] campos(String linha, String tipo, int quantidade, int numero) {
        String[] campos = linha.split(";", -1);
        if (campos.length != quantidade || !campos[0].equals(tipo)) {
            throw invalido(numero, "esperado um registro " + tipo + " com " + quantidade + " campos");
        }
        return campos;
    }

    private static BigDecimal kwh(String texto, int numero) {
        if (!texto.strip().matches("\\d{1,9}(\\.\\d{1," + CASAS_DO_KWH + "})?")) {
            throw invalido(numero, "'" + texto + "' não é uma quantidade de kWh");
        }
        return new BigDecimal(texto.strip());
    }

    private static YearMonth mes(String texto) {
        try {
            return YearMonth.parse(texto.strip());
        } catch (DateTimeParseException erro) {
            throw invalido(1, "'" + texto + "' não é um mês (AAAA-MM)");
        }
    }

    private static RegraViolada invalido(int linha, String motivo) {
        return RegraViolada.invalida("relatorio-invalido", "Linha " + linha + ": " + motivo + ".");
    }
}
