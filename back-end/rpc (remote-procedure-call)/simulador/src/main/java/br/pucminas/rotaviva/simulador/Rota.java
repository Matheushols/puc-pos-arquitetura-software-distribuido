package br.pucminas.rotaviva.simulador;

import java.util.ArrayList;
import java.util.List;

/**
 * The planned route of the example, Contagem to Vitoria by BR-381 and BR-262 (the same polyline of the
 * corridor seeded in Monitoramento), walked on a sphere.
 */
public final class Rota {

    /** A point on the route, with the heading of the stretch it is on. */
    public record Ponto(double latitude, double longitude, double rumoGraus) {

        /** The point moved sideways, to the left of the heading (north on this west-to-east route). */
        public Ponto aoLado(double metros) {
            double[] destino = projetar(latitude, longitude, rumoGraus - 90, metros);
            return new Ponto(destino[0], destino[1], rumoGraus);
        }
    }

    private static final double RAIO_DA_TERRA_M = 6_371_008.8;

    /** latitude, longitude. */
    private static final double[][] CONTAGEM_VITORIA = {
            { -19.9321, -44.0539 }, { -19.9191, -43.9386 }, { -19.8858, -43.8065 }, { -19.8126, -43.1735 },
            { -20.2286, -42.6464 }, { -20.3014, -42.4772 }, { -20.2578, -42.0336 }, { -20.2343, -41.5104 },
            { -20.3394, -41.1350 }, { -20.3155, -40.3128 } };

    public static final Rota CONTAGEM_A_VITORIA = new Rota(CONTAGEM_VITORIA);

    private final double[][] vertices;
    private final double[] acumulado;

    Rota(double[][] vertices) {
        this.vertices = vertices;
        this.acumulado = new double[vertices.length];
        for (int i = 1; i < vertices.length; i++) {
            acumulado[i] = acumulado[i - 1] + distancia(vertices[i - 1], vertices[i]);
        }
    }

    public double comprimentoM() {
        return acumulado[acumulado.length - 1];
    }

    /** The point {@code metros} from the start, heading to the end ({@code ida}) or back to the start. */
    public Ponto em(double metros, boolean ida) {
        double alvo = Math.clamp(metros, 0, comprimentoM());
        int trecho = 1;
        while (trecho < vertices.length - 1 && acumulado[trecho] < alvo) {
            trecho++;
        }
        double[] de = vertices[trecho - 1];
        double[] ate = vertices[trecho];
        double rumo = rumo(de, ate);
        double[] ponto = projetar(de[0], de[1], rumo, alvo - acumulado[trecho - 1]);
        return new Ponto(ponto[0], ponto[1], ida ? rumo : (rumo + 180) % 360);
    }

    List<double[]> vertices() {
        return new ArrayList<>(List.of(vertices));
    }

    static double distancia(double[] de, double[] ate) {
        double lat1 = Math.toRadians(de[0]);
        double lat2 = Math.toRadians(ate[0]);
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians(ate[1] - de[1]);
        double a = Math.pow(Math.sin(dLat / 2), 2) + Math.cos(lat1) * Math.cos(lat2) * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * RAIO_DA_TERRA_M * Math.asin(Math.sqrt(a));
    }

    private static double rumo(double[] de, double[] ate) {
        double lat1 = Math.toRadians(de[0]);
        double lat2 = Math.toRadians(ate[0]);
        double dLon = Math.toRadians(ate[1] - de[1]);
        double y = Math.sin(dLon) * Math.cos(lat2);
        double x = Math.cos(lat1) * Math.sin(lat2) - Math.sin(lat1) * Math.cos(lat2) * Math.cos(dLon);
        return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
    }

    private static double[] projetar(double latitude, double longitude, double rumoGraus, double metros) {
        double angulo = metros / RAIO_DA_TERRA_M;
        double rumo = Math.toRadians(rumoGraus);
        double lat1 = Math.toRadians(latitude);
        double lon1 = Math.toRadians(longitude);
        double lat2 = Math.asin(Math.sin(lat1) * Math.cos(angulo) + Math.cos(lat1) * Math.sin(angulo) * Math.cos(rumo));
        double lon2 = lon1 + Math.atan2(Math.sin(rumo) * Math.sin(angulo) * Math.cos(lat1),
                Math.cos(angulo) - Math.sin(lat1) * Math.sin(lat2));
        return new double[] { Math.toDegrees(lat2), Math.toDegrees(lon2) };
    }
}
