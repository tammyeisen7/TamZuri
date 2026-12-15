package com.tamzuri.backend.config;

import com.tamzuri.backend.model.*;
import com.tamzuri.backend.repository.ContactoRepository;
import com.tamzuri.backend.repository.IncidenciaRepository;
import com.tamzuri.backend.repository.RutaRepository;
import com.tamzuri.backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/** Crea datos de prueba al arrancar (solo si no existen). */
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final ContactoRepository contactoRepository;
    private final RutaRepository rutaRepository;
    private final IncidenciaRepository incidenciaRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (!usuarioRepository.existsByEmail("demo@tamzuri.com")) {
            crearUsuariosYContactos();
        }
        // Entrega 4: un par de trayectos antiguos para que el historial no salga vacío
        Usuario demo = usuarioRepository.findByEmail("demo@tamzuri.com").orElseThrow();
        if (rutaRepository.countByUsuarioId(demo.getId()) == 0) {
            crearRutasDeEjemplo(demo);
        }
    }

    private void crearUsuariosYContactos() {
        Usuario demo = new Usuario();
        demo.setNombre("Usuaria Demo");
        demo.setEmail("demo@tamzuri.com");
        demo.setPassword(passwordEncoder.encode("123456"));
        demo.setPinSeguridad(passwordEncoder.encode("1234"));
        demo.setTelefono("600111222");
        usuarioRepository.save(demo);

        Usuario admin = new Usuario();
        admin.setNombre("Administrador");
        admin.setEmail("admin@tamzuri.com");
        admin.setPassword(passwordEncoder.encode("admin123"));
        admin.setPinSeguridad(passwordEncoder.encode("0000"));
        admin.setRol("ADMIN");
        usuarioRepository.save(admin);

        crearContacto("Mamá", "655178345", demo);
        crearContacto("Hermana", "611223344", demo);
    }

    private void crearRutasDeEjemplo(Usuario demo) {
        ContactoConfianza contacto = contactoRepository.findByUsuarioId(demo.getId()).stream().findFirst().orElse(null);
        LocalDateTime hace2dias = LocalDateTime.now().minusDays(2).withHour(22).withMinute(10);

        // Trayecto normal: estación de tren -> Plaza de España (Alcázar de San Juan)
        crearRuta(demo, contacto, 39.3963, -3.2077, 39.3905, -3.2085, "Plaza de España, Alcázar de San Juan",
                hace2dias, 18, 780.0);

        // Trayecto con una parada resuelta con el PIN
        LocalDateTime ayer = LocalDateTime.now().minusDays(1).withHour(23).withMinute(5);
        Ruta r = crearRuta(demo, contacto, 39.3889, -3.2155, 39.3936, -3.2020, "Calle Castelar, Alcázar de San Juan",
                ayer, 22, 1240.0);
        Incidencia i = new Incidencia();
        i.setRuta(r);
        i.setTipo(TipoIncidencia.PARADA);
        i.setEstado(EstadoIncidencia.RESUELTA);
        i.setLatitud(39.3910);
        i.setLongitud(-3.2100);
        i.setFechaCreacion(ayer.plusMinutes(9));
        i.setFechaResolucion(ayer.plusMinutes(9).plusSeconds(20));
        incidenciaRepository.save(i);
    }

    private Ruta crearRuta(Usuario u, ContactoConfianza c, double oLat, double oLng, double dLat, double dLng,
                           String destino, LocalDateTime inicio, int minutos, double metros) {
        Ruta r = new Ruta();
        r.setTokenSeguimiento(UUID.randomUUID().toString());
        r.setUsuario(u);
        r.setContacto(c);
        r.setOrigenLat(oLat);
        r.setOrigenLng(oLng);
        r.setDestinoLat(dLat);
        r.setDestinoLng(dLng);
        r.setDestinoNombre(destino);
        r.setEstado(EstadoRuta.FINALIZADA);
        r.setFechaInicio(inicio);
        r.setFechaFin(inicio.plusMinutes(minutos));
        r.setUltimaActualizacion(inicio.plusMinutes(minutos));
        r.setDistanciaRecorrida(metros);
        return rutaRepository.save(r);
    }

    private void crearContacto(String nombre, String telefono, Usuario u) {
        ContactoConfianza c = new ContactoConfianza();
        c.setNombre(nombre);
        c.setTelefono(telefono);
        c.setUsuario(u);
        contactoRepository.save(c);
    }
}
