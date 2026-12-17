package br.pucminas.rotaviva.monitoramento.persistencia;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import br.pucminas.rotaviva.monitoramento.v1.Coordenada;

/** Well-Known Text of the fences: coordinates go as "longitude latitude" in degrees. */
final class Wkt {

    private static final double MICROGRAUS = 1_000_000.0;

    private Wkt() {
    }

    static String linha(List<Coordenada> pontos) {
        return "SRID=4326;LINESTRING(" + coordenadas(pontos) + ")";
    }

    /** Closes the ring when the last vertex is not the first one. */
    static String poligono(List<Coordenada> vertices) {
        List<Coordenada> anel = new ArrayList<>(vertices);
        if (!anel.getFirst().equals(anel.getLast())) {
            anel.add(anel.getFirst());
        }
        return "SRID=4326;POLYGON((" + coordenadas(anel) + "))";
    }

    /** Reads the coordinates of ST_AsText of a LINESTRING or a POLYGON with one ring. */
    static List<Coordenada> coordenadasDe(String texto) {
        String miolo = texto.substring(texto.lastIndexOf('(') + 1, texto.indexOf(')'));
        List<Coordenada> pontos = new ArrayList<>();
        for (String par : miolo.split(",")) {
            String[] lonLat = par.trim().split("\\s+");
            pontos.add(Coordenada.newBuilder()
                    .setLongitudeE6((int) Math.round(Double.parseDouble(lonLat[0]) * MICROGRAUS))
                    .setLatitudeE6((int) Math.round(Double.parseDouble(lonLat[1]) * MICROGRAUS))
                    .build());
        }
        return pontos;
    }

    private static String coordenadas(List<Coordenada> pontos) {
        return pontos.stream()
                .map(ponto -> ponto.getLongitudeE6() / MICROGRAUS + " " + ponto.getLatitudeE6() / MICROGRAUS)
                .collect(Collectors.joining(", "));
    }
}
