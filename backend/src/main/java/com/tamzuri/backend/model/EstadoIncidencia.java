package com.tamzuri.backend.model;

public enum EstadoIncidencia {
    PENDIENTE,       // esperando a que la usuaria introduzca el PIN
    RESUELTA,        // PIN correcto: la usuaria está bien
    ALERTA_ENVIADA   // se ha avisado al contacto de confianza
}
