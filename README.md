# TamZuri

Sistema de acompañamiento seguro en trayectos cotidianos. Proyecto Intermodular DAM · IES Juan Bosco.

La usuaria inicia un trayecto en la **app Android**. Su contacto de confianza lo sigue en directo desde el **navegador** con un enlace, sin instalar nada. Si se detecta una parada o un desvío, la app pide el PIN de seguridad. Si no se introduce a tiempo, se envía una alerta.

## Estructura

| Carpeta | Contenido |
|---|---|
| `backend/` | API REST con Spring Boot 4 (Java 17) + MySQL. También sirve el visor web y el panel de administración (`src/main/resources/static`). |
| `android/` | App Android en Kotlin + Jetpack Compose (MVVM). |
| `pruebas/` | Colección de Postman y script de pruebas de la API. |

## Cómo arrancarlo en local

1. **MySQL** encendido, con el esquema `tamzuri`. El usuario y la contraseña están en `backend/src/main/resources/application.properties`. Las tablas nuevas se crean solas al arrancar.
2. **Backend**: abre `backend/` en IntelliJ y ejecuta `BackendApplication`. Arranca en http://localhost:8080
3. **App**: abre `android/` en Android Studio y ejecútala en el emulador. La app llama al backend en `10.0.2.2:8080`.
4. **Visor web**: es el enlace que genera la app (`http://localhost:8080/seguimiento/{token}`). Ábrelo en el navegador del PC.
5. **Panel de administración**: http://localhost:8080/admin

### Usuarios de prueba (se crean al arrancar)

| Email | Contraseña | PIN | Rol |
|---|---|---|---|
| demo@tamzuri.com | 123456 | 1234 | USER |
| admin@tamzuri.com | admin123 | 0000 | ADMIN |

## Endpoints principales

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/api/auth/registro`, `/api/auth/login` | Registro e inicio de sesión (devuelven JWT y rol) |
| GET/POST/PUT/DELETE | `/api/contactos` | CRUD de contactos de confianza |
| POST | `/api/rutas` | Inicia un trayecto y devuelve el enlace de seguimiento |
| GET | `/api/rutas/activa` | Trayecto en curso (404 si no hay) |
| GET | `/api/rutas?pagina=0&tamano=10` | Historial paginado |
| POST | `/api/rutas/{id}/ubicaciones` | Envía una posición GPS. Responde si hay incidencia |
| POST | `/api/rutas/{id}/verificar-pin` | Verifica el PIN ante una incidencia |
| POST | `/api/rutas/{id}/alerta` | Alerta `SIN_RESPUESTA` o `SOS` |
| POST | `/api/rutas/{id}/finalizar` | Fin del trayecto |
| GET | `/api/seguimiento/{token}` | **Público**: datos que ve el contacto |
| GET | `/api/lugares?q=...` | Busca direcciones (OpenStreetMap / Nominatim) |
| GET/PATCH | `/api/admin/...` | Solo ADMIN: estadísticas y gestión de usuarios |

## Parámetros de la detección (application.properties)

`tamzuri.parada-minutos=3`, `tamzuri.desvio-metros=200`, `tamzuri.cuenta-atras-segundos=60`… Para una demo rápida se pueden bajar, por ejemplo a `parada-minutos=1` y `cuenta-atras-segundos=30`.

## Probar el GPS en el emulador

En el emulador, abre **⋯ (Extended controls) → Location**. Desde ahí puedes:

- fijar un punto y pulsar **Set location**;
- usar la pestaña **Routes** para simular un recorrido.

Para provocar una **parada**, deja la misma posición fija durante más de `parada-minutos`. Para provocar un **desvío**, mueve el punto más de 200 m en dirección contraria al destino.
