package br.pucminas.largada.numeronafoto.ocr;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RN10: the bib numbers in a photo. Marks of digit shape are grouped in rows of the same height; each row of one to
 * five recognised digits is a number. The confidence of a number is that of its worst digit.
 */
public final class LeitorDeNumeros {

    static final double CONFIANCA_MINIMA = 0.55;
    private static final int ALTURA_MINIMA = 12;
    private static final int DIGITOS_MAXIMOS = 5;

    private LeitorDeNumeros() {
    }

    public record NumeroLido(int numero, double confianca) {
    }

    public static List<NumeroLido> ler(Jpeg.Cinza imagem) {
        boolean[][] tinta = Componentes.binarizar(imagem);
        List<Componentes.Caixa> candidatos = Componentes.encontrar(tinta).stream()
                .filter(c -> pareceDigito(c, imagem.altura())).sorted(Comparator.comparingInt(Componentes.Caixa::x)).toList();
        Map<Integer, Double> numeros = new LinkedHashMap<>();
        for (List<Componentes.Caixa> fileira : fileiras(candidatos)) {
            if (fileira.size() > DIGITOS_MAXIMOS) {
                continue;
            }
            int numero = 0;
            double confianca = 1;
            for (Componentes.Caixa caixa : fileira) {
                Modelos.Leitura leitura = Modelos.reconhecer(Forma.de(Componentes.recortar(tinta, caixa)));
                numero = numero * 10 + leitura.digito();
                confianca = Math.min(confianca, leitura.semelhanca());
            }
            if (confianca >= CONFIANCA_MINIMA && numero > 0) {
                numeros.merge(numero, confianca, Math::max);
            }
        }
        return numeros.entrySet().stream().map(e -> new NumeroLido(e.getKey(), e.getValue())).toList();
    }

    private static boolean pareceDigito(Componentes.Caixa c, int alturaDaImagem) {
        double proporcao = (double) c.largura() / c.altura();
        return c.altura() >= ALTURA_MINIMA && c.altura() < alturaDaImagem / 2
                && proporcao > 0.08 && proporcao < 1.0 && c.preenchimento() > 0.08 && c.preenchimento() < 0.85;
    }

    /** Neighbours of similar height and top, close to each other, are digits of the same number. */
    private static List<List<Componentes.Caixa>> fileiras(List<Componentes.Caixa> candidatos) {
        List<List<Componentes.Caixa>> fileiras = new ArrayList<>();
        for (Componentes.Caixa caixa : candidatos) {
            List<Componentes.Caixa> destino = null;
            for (List<Componentes.Caixa> fileira : fileiras) {
                if (continua(fileira.getLast(), caixa)) {
                    destino = fileira;
                    break;
                }
            }
            if (destino == null) {
                destino = new ArrayList<>();
                fileiras.add(destino);
            }
            destino.add(caixa);
        }
        return fileiras;
    }

    private static boolean continua(Componentes.Caixa anterior, Componentes.Caixa seguinte) {
        double altura = Math.max(anterior.altura(), seguinte.altura());
        return Math.abs(anterior.altura() - seguinte.altura()) <= altura * 0.25
                && Math.abs(anterior.y() - seguinte.y()) <= altura * 0.25
                && seguinte.x() - anterior.direita() <= altura * 0.8
                && seguinte.x() >= anterior.direita() - 1;
    }
}
