package br.pucminas.balcao.estoque.consulta;

final class Distancia {

    private static final double RAIO_DA_TERRA_KM = 6_371;

    private Distancia() {
    }

    /** Haversine, rounded to the 100 m the app shows. */
    static double km(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1) / 2;
        double dLon = Math.toRadians(lon2 - lon1) / 2;
        double a = Math.pow(Math.sin(dLat), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLon), 2);
        return Math.round(2 * RAIO_DA_TERRA_KM * Math.asin(Math.sqrt(a)) * 10) / 10.0;
    }
}
