package br.pucminas.largada.numeronafoto.ocr;

/**
 * The ten digits as strokes in a box 6 wide and 10 tall. They are drawn, not read from a font, so the function
 * needs no font installed in its image (a distroless native image has none). The photographer simulator prints
 * the bibs with the same shapes.
 */
public final class Glifos {

    private Glifos() {
    }

    public static final double LARGURA = 6;
    public static final double ALTURA = 10;

    /** Each digit is a list of polylines; each polyline a list of points {x, y}, with y growing downwards. */
    public static double[][][] de(int digito) {
        return switch (digito) {
            case 0 -> new double[][][]{{{3, 0}, {5, 1}, {6, 3}, {6, 7}, {5, 9}, {3, 10}, {1, 9}, {0, 7}, {0, 3}, {1, 1}, {3, 0}}};
            case 1 -> new double[][][]{{{1.2, 2.2}, {3.6, 0}, {3.6, 10}}};
            case 2 -> new double[][][]{{{0.4, 2}, {1.5, 0.4}, {3, 0}, {4.5, 0.4}, {5.6, 2}, {5.6, 3.6}, {4.6, 5}, {0, 10}, {6, 10}}};
            case 3 -> new double[][][]{{{0.4, 1}, {2, 0}, {4, 0}, {5.5, 1}, {5.6, 3.4}, {4, 4.9}, {2.4, 4.9}},
                    {{4, 4.9}, {5.8, 6.4}, {5.8, 8.6}, {4, 10}, {2, 10}, {0.2, 9}}};
            case 4 -> new double[][][]{{{4.6, 10}, {4.6, 0}, {0, 7}, {6, 7}}};
            case 5 -> new double[][][]{{{5.6, 0}, {1, 0}, {0.5, 4.6}, {2.5, 4}, {4.5, 4.3}, {5.8, 6}, {5.8, 8}, {4.5, 9.6}, {2.5, 10}, {0.2, 9}}};
            case 6 -> new double[][][]{{{5.2, 0.6}, {3.6, 0}, {2, 0.3}, {0.7, 2}, {0, 5}, {0, 7.5}, {1, 9.5}, {3, 10}, {5, 9.5},
                    {6, 7.5}, {5.6, 5.6}, {4, 4.5}, {2, 4.6}, {0.2, 6}}};
            case 7 -> new double[][][]{{{0, 0}, {6, 0}, {2.4, 10}}};
            case 8 -> new double[][][]{{{3, 0}, {5, 0.7}, {5.3, 2.5}, {3, 4.7}, {0.7, 2.5}, {1, 0.7}, {3, 0}},
                    {{3, 4.7}, {5.8, 6.5}, {5.8, 8.6}, {3, 10}, {0.2, 8.6}, {0.2, 6.5}, {3, 4.7}}};
            case 9 -> girar(de(6));
            default -> throw new IllegalArgumentException("Digito " + digito);
        };
    }

    /** A 9 is a 6 turned upside down. */
    private static double[][][] girar(double[][][] tracos) {
        double[][][] girados = new double[tracos.length][][];
        for (int t = 0; t < tracos.length; t++) {
            girados[t] = new double[tracos[t].length][];
            for (int p = 0; p < tracos[t].length; p++) {
                girados[t][p] = new double[]{LARGURA - tracos[t][p][0], ALTURA - tracos[t][p][1]};
            }
        }
        return girados;
    }
}
