"""Pruebas de extremo a extremo de la API TamZuri (equivalente a una colección de Postman).
Uso: arrancar el backend con  --tamzuri.parada-minutos=1 --tamzuri.cuenta-atras-segundos=20 --tamzuri.margen-servidor-segundos=10
y ejecutar:  python prueba_api.py   (tarda unos 2 minutos por la prueba de parada)."""
import json, time, urllib.request, urllib.error, urllib.parse, sys

BASE = "http://localhost:8080"
resultados = []

def req(metodo, ruta, cuerpo=None, token=None, raw=None):
    data = raw if raw is not None else (json.dumps(cuerpo).encode() if cuerpo is not None else None)
    r = urllib.request.Request(BASE + ruta, data=data, method=metodo)
    r.add_header("Content-Type", "application/json")
    if token: r.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(r) as res:
            txt = res.read().decode()
            ct = res.headers.get("Content-Type", "")
            return res.status, (json.loads(txt) if txt and "json" in ct else txt)
    except urllib.error.HTTPError as e:
        txt = e.read().decode()
        try: return e.code, json.loads(txt)
        except Exception: return e.code, txt

def check(nombre, cond, extra=""):
    resultados.append((nombre, cond))
    print(("OK   " if cond else "FALLO") + " | " + nombre + (" | " + str(extra) if extra and not cond else ""))

# ---------- Autenticación ----------
s, b = req("POST", "/api/auth/login", {"email": "demo@tamzuri.com", "password": "mala"})
check("Login con contraseña incorrecta -> 401", s == 401, b)
s, b = req("POST", "/api/auth/login", {"email": "demo@tamzuri.com", "password": "123456"})
check("Login correcto devuelve token y rol", s == 200 and b["rol"] == "USER", b)
T = b["token"]
s, b = req("POST", "/api/auth/registro", {"nombre": "X", "email": "demo@tamzuri.com", "password": "123456", "pin": "1234", "telefono": ""})
check("Registro con email repetido -> 409", s == 409, b)
s, b = req("GET", "/api/rutas/activa")
check("Sin token -> 401 con mensaje JSON", s == 401 and b["message"] == "Necesitas iniciar sesión", b)
s, b = req("GET", "/api/admin/usuarios", token=T)
check("Usuaria normal en /api/admin -> 403", s == 403, b)

# ---------- Contactos ----------
s, contactos = req("GET", "/api/contactos", token=T)
check("Listar contactos", s == 200 and len(contactos) >= 1, contactos)
cid = contactos[0]["id"]
s, b = req("POST", "/api/contactos", {"nombre": "Prueba", "telefono": "abc"}, token=T)
check("Contacto con teléfono no válido -> 400", s == 400, b)

# ---------- Iniciar ruta ----------
# Salida: estación de tren de Alcázar. Destino: unos 700 m al sur.
O = (39.3963, -3.2077); D = (39.3900, -3.2085)
s, b = req("POST", "/api/rutas", {"contactoId": cid, "origenLat": 95, "origenLng": O[1], "destinoLat": D[0], "destinoLng": D[1]}, token=T)
check("Ruta con latitud imposible -> 400", s == 400, b)
s, b = req("POST", "/api/rutas", {"contactoId": 9999, "origenLat": O[0], "origenLng": O[1], "destinoLat": D[0], "destinoLng": D[1]}, token=T)
check("Ruta con contacto ajeno/inexistente -> 404", s == 404, b)
s, ruta = req("POST", "/api/rutas", {"contactoId": cid, "origenLat": O[0], "origenLng": O[1], "destinoLat": D[0], "destinoLng": D[1], "destinoNombre": "Plaza de España"}, token=T)
check("Iniciar ruta -> 201 con enlace", s == 201 and ruta["enlace"].startswith("http://localhost:8080/seguimiento/"), ruta)
rid, tok = ruta["id"], ruta["tokenSeguimiento"]
print("     enlace:", ruta["enlace"])
s, b = req("POST", "/api/rutas", {"contactoId": cid, "origenLat": O[0], "origenLng": O[1], "destinoLat": D[0], "destinoLng": D[1]}, token=T)
check("Segunda ruta a la vez -> 409", s == 409, b)
s, b = req("GET", "/api/rutas/activa", token=T)
check("Consultar ruta activa", s == 200 and b["id"] == rid, b)

# ---------- Visor web (público) ----------
s, b = req("GET", "/api/seguimiento/" + tok)
check("Seguimiento público sin token JWT -> 200", s == 200 and b["estado"] == "ACTIVA" and b["nombreUsuaria"] == "Usuaria Demo", b)
check("Seguimiento no expone email ni teléfono", "email" not in json.dumps(b) and "600111222" not in json.dumps(b))
s, b = req("GET", "/api/seguimiento/no-existe")
check("Token de seguimiento falso -> 404", s == 404, b)
s, html = req("GET", "/seguimiento/" + tok)
check("Página HTML del mapa se sirve en /seguimiento/{token}", s == 200 and "leaflet" in html.lower(), s)
s, html = req("GET", "/admin")
check("Panel admin HTML se sirve en /admin", s == 200 and "Panel de administración" in html, s)

# ---------- GPS: avanzar hacia el destino ----------
def punto(lat, lng):
    return req("POST", f"/api/rutas/{rid}/ubicaciones", {"latitud": lat, "longitud": lng, "precision": 8.0}, token=T)
for i in range(1, 4):
    lat = O[0] + (D[0] - O[0]) * i / 6; lng = O[1] + (D[1] - O[1]) * i / 6
    s, b = punto(lat, lng)
check("Enviar ubicaciones avanzando: sin incidencia", s == 200 and b["incidencia"] is None and b["estadoRuta"] == "ACTIVA", b)
dist_mitad = b["distanciaDestino"]

# ---------- Desvío ----------
s, b = punto(39.3963 + 0.0010, -3.2079)  # vuelve ~400 m hacia atrás
check("Alejarse del destino -> incidencia DESVIO", s == 200 and b["incidencia"] == "DESVIO" and b["estadoRuta"] == "INCIDENCIA", b)
s, b = req("GET", "/api/seguimiento/" + tok)
check("Visor web ve el estado INCIDENCIA", b["estado"] == "INCIDENCIA", b["estado"])
s, b = req("POST", f"/api/rutas/{rid}/verificar-pin", {"pin": "12"}, token=T)
check("PIN con formato incorrecto -> 400", s == 400, b)
s, b = req("POST", f"/api/rutas/{rid}/verificar-pin", {"pin": "9999"}, token=T)
check("PIN incorrecto (1er intento) -> queda 1 intento, sin alerta", s == 200 and not b["correcto"] and not b["alertaEnviada"] and b["intentosRestantes"] == 1, b)
s, b = req("POST", f"/api/rutas/{rid}/verificar-pin", {"pin": "1234"}, token=T)
check("PIN correcto -> ruta vuelve a ACTIVA", s == 200 and b["correcto"] and b["estadoRuta"] == "ACTIVA", b)
s, b = req("POST", f"/api/rutas/{rid}/verificar-pin", {"pin": "1234"}, token=T)
check("Verificar PIN sin incidencia pendiente -> 409", s == 409, b)

# ---------- Parada + escalado automático del servidor ----------
P = (39.3935, -3.2080)
punto(*P)
print("     esperando 65 s quieta en el mismo sitio (parada configurada a 1 min para la prueba)...")
t0 = time.time(); inc = None
while time.time() - t0 < 75:
    time.sleep(10)
    s, b = punto(P[0] + 0.00005, P[1])
    if b.get("incidencia"): inc = b; break
check("Quieta más de 1 minuto -> incidencia PARADA", inc is not None and inc["incidencia"] == "PARADA", inc)
print("     sin responder al PIN: el servidor debe enviar la alerta solo (20 s + 10 s de margen)...")
time.sleep(45)
s, b = req("GET", "/api/seguimiento/" + tok)
tipos = [(i["tipo"], i["estado"]) for i in b["incidencias"]]
check("Sin respuesta -> el servidor escala a ALERTA (SIN_RESPUESTA)", b["estado"] == "ALERTA" and ("SIN_RESPUESTA", "ALERTA_ENVIADA") in tipos, tipos)
check("La parada queda marcada como ALERTA_ENVIADA", ("PARADA", "ALERTA_ENVIADA") in tipos, tipos)
s, b = req("POST", f"/api/rutas/{rid}/verificar-pin", {"pin": "1234"}, token=T)
check("Tras la alerta, PIN correcto -> la usuaria confirma que está bien", b["correcto"] and b["estadoRuta"] == "ACTIVA", b)

# ---------- SOS ----------
s, b = req("POST", f"/api/rutas/{rid}/alerta", {"tipo": "OTRA"}, token=T)
check("Alerta con tipo no válido -> 400", s == 400, b)
s, b = req("POST", f"/api/rutas/{rid}/alerta", {"tipo": "SOS", "latitud": P[0], "longitud": P[1]}, token=T)
check("Botón SOS -> ALERTA", s == 200 and b["estado"] == "ALERTA", b)

# ---------- PIN incorrecto dos veces = alerta ----------
s, b = req("POST", f"/api/rutas/{rid}/verificar-pin", {"pin": "1234"}, token=T)
punto(39.3963 + 0.0030, -3.2079)  # desvío grande
s, b = req("GET", "/api/rutas/activa", token=T)
check("Nuevo desvío detectado", b["incidenciaPendiente"] == "DESVIO", b)
req("POST", f"/api/rutas/{rid}/verificar-pin", {"pin": "1111"}, token=T)
s, b = req("POST", f"/api/rutas/{rid}/verificar-pin", {"pin": "2222"}, token=T)
check("Segundo PIN incorrecto -> alerta PIN_INCORRECTO", b["alertaEnviada"] and b["estadoRuta"] == "ALERTA", b)

# ---------- Llegada y fin ----------
req("POST", f"/api/rutas/{rid}/verificar-pin", {"pin": "1234"}, token=T)
s, b = punto(D[0] + 0.0002, D[1])
check("Cerca del destino -> llegada=true", b["llegada"] is True, b)
s, b = req("POST", f"/api/rutas/{rid}/finalizar", token=T)
check("Finalizar ruta -> FINALIZADA con distancia", s == 200 and b["estado"] == "FINALIZADA" and b["distanciaRecorrida"] > 0, b)
s, b = req("POST", f"/api/rutas/{rid}/finalizar", token=T)
check("Finalizar dos veces -> 409", s == 409, b)
s, b = req("POST", f"/api/rutas/{rid}/ubicaciones", {"latitud": 1, "longitud": 1}, token=T)
check("Enviar GPS a ruta finalizada -> 409", s == 409, b)
s, b = req("GET", "/api/seguimiento/" + tok)
check("Visor: finalizada y sin recorrido visible (privacidad)", b["estado"] == "FINALIZADA" and b["recorrido"] == [], b["estado"])

# ---------- Ruta sin alertas: se borran los puntos ----------
s, r2 = req("POST", "/api/rutas", {"contactoId": cid, "origenLat": O[0], "origenLng": O[1], "destinoLat": D[0], "destinoLng": D[1], "destinoNombre": "Casa"}, token=T)
req("POST", f"/api/rutas/{r2['id']}/ubicaciones", {"latitud": 39.3950, "longitud": -3.2078}, token=T)
s, b = req("POST", f"/api/rutas/{r2['id']}/finalizar", token=T)
check("Segunda ruta sin incidencias finalizada", b["estado"] == "FINALIZADA", b)

# ---------- Historial ----------
s, b = req("GET", "/api/rutas?pagina=0&tamano=2", token=T)
check("Historial paginado (tamaño 2)", s == 200 and len(b["contenido"]) == 2 and b["totalElementos"] >= 4 and b["totalPaginas"] >= 2, b)
s, b = req("GET", "/api/rutas?pagina=abc", token=T)
check("Parámetro de página no numérico -> 400", s == 400, b)
s, b = req("POST", "/api/rutas", raw=b"{esto no es json", token=T)
check("JSON mal formado -> 400", s == 400, b)

# ---------- Administración ----------
s, a = req("POST", "/api/auth/login", {"email": "admin@tamzuri.com", "password": "admin123"})
A = a["token"]
s, b = req("GET", "/api/admin/estadisticas", token=A)
check("Admin: estadísticas", s == 200 and b["usuarios"] >= 2, b)
s, b = req("GET", "/api/admin/usuarios?buscar=demo&pagina=0&tamano=10", token=A)
check("Admin: buscar usuarios", s == 200 and b["contenido"][0]["email"] == "demo@tamzuri.com", b)
demo_id = b["contenido"][0]["id"]
s, b = req("PATCH", f"/api/admin/usuarios/{demo_id}/activo", {"activo": False}, token=A)
check("Admin: desactivar usuaria", s == 200 and b["activo"] is False, b)
s, b = req("GET", "/api/contactos", token=T)
check("Token de usuaria desactivada deja de valer -> 401", s == 401, b)
s, b = req("POST", "/api/auth/login", {"email": "demo@tamzuri.com", "password": "123456"})
check("Login de usuaria desactivada -> 403", s == 403, b)
s, b = req("PATCH", f"/api/admin/usuarios/{demo_id}/activo", {"activo": True}, token=A)
check("Admin: reactivar usuaria", s == 200 and b["activo"] is True, b)
s, b = req("PATCH", f"/api/admin/usuarios/{a['id']}/activo", {"activo": False}, token=A)
check("Admin no puede desactivarse a sí mismo -> 400", s == 400, b)

# ---------- Borrar contacto usado en rutas ----------
s, nuevo = req("POST", "/api/contactos", {"nombre": "Temporal", "telefono": "+34 600 000 001"}, token=T)
s, r3 = req("POST", "/api/rutas", {"contactoId": nuevo["id"], "origenLat": O[0], "origenLng": O[1], "destinoLat": D[0], "destinoLng": D[1]}, token=T)
req("POST", f"/api/rutas/{r3['id']}/finalizar", token=T)
s, b = req("DELETE", f"/api/contactos/{nuevo['id']}", token=T)
check("Borrar contacto usado en una ruta -> 204 (la ruta se conserva)", s == 204, b)
s, b = req("GET", f"/api/rutas/{r3['id']}", token=T)
check("La ruta antigua queda sin contacto", s == 200 and b["contactoId"] is None, b)

# ---------- Buscador de direcciones ----------
s, b = req("GET", "/api/lugares?q=ab", token=T)
check("Buscar dirección con menos de 3 letras -> 400", s == 400, b)
s, b = req("GET", "/api/lugares?q=" + urllib.parse.quote("Plaza de España Alcázar de San Juan"), token=T)
check("Buscar dirección -> 200 (o 502 controlado si no hay internet)", s in (200, 502), (s, b))
print("     buscador:", s, (b[:1] if isinstance(b, list) else b.get("message")))

total = len(resultados); ok = sum(1 for _, c in resultados if c)
print(f"\nRESULTADO: {ok}/{total} pruebas correctas")
sys.exit(0 if ok == total else 1)
