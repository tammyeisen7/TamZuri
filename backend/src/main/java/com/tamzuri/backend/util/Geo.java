package com.tamzuri.backend.util;

/** Cálculos geográficos sencillos. */
public final class Geo {

    private static final double RADIO_TIERRA_M = 6_371_000;

    private Geo() {}

    /** Distancia en metros entre dos coordenadas (fórmula de Haversine). */
    public static double distanciaMetros(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return RADIO_TIERRA_M * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
