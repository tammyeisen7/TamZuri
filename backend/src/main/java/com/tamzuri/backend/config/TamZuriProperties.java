package com.tamzuri.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parámetros de la detección de incidencias (se cambian en application.properties
 * sin tocar el código; para la demo se pueden bajar los tiempos).
 *
 * @param urlPublica          dirección con la que se construye el enlace que recibe el contacto
 * @param paradaMinutos       minutos quieta (sin moverse más de radioParadaMetros) para avisar de parada
 * @param radioParadaMetros   metros que hay que moverse para que no cuente como parada
 * @param desvioMetros        metros que se puede alejar del destino antes de avisar de desvío
 * @param llegadaMetros       a esta distancia del destino se considera que ha llegado
 * @param cuentaAtrasSegundos tiempo que tiene la usuaria para introducir el PIN
 * @param margenServidorSegundos si pasado cuentaAtras + margen la app no ha respondido, avisa el servidor
 * @param intentosPin         PIN incorrectos permitidos antes de mandar la alerta
 */
@ConfigurationProperties(prefix = "tamzuri")
public record TamZuriProperties(
        String urlPublica,
        int paradaMinutos,
        int radioParadaMetros,
        int desvioMetros,
        int llegadaMetros,
        int cuentaAtrasSegundos,
        int margenServidorSegundos,
        int intentosPin
) {}
