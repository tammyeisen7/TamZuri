package com.tamzuri.backend.model;

public enum TipoIncidencia {
    PARADA,          // demasiado tiempo parada en el mismo sitio
    DESVIO,          // se está alejando del destino
    SIN_RESPUESTA,   // la cuenta atrás terminó sin introducir el PIN
    PIN_INCORRECTO,  // se introdujo un PIN que no es el suyo
    SOS              // la usuaria pulsó el botón de emergencia
}
