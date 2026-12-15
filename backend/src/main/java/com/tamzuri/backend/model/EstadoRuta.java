package com.tamzuri.backend.model;

/**
 * Estados por los que pasa una ruta.
 * ACTIVA      -> la usuaria va de camino y todo está bien.
 * INCIDENCIA  -> se ha detectado una parada o un desvío y se espera el PIN.
 * ALERTA      -> no hubo respuesta o el PIN fue incorrecto: se ha avisado al contacto.
 * FINALIZADA  -> la usuaria ha terminado el trayecto.
 */
public enum EstadoRuta {
    ACTIVA, INCIDENCIA, ALERTA, FINALIZADA
}
