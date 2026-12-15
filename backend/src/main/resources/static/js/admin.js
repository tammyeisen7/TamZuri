/*
 * Panel de administración: login con JWT, estadísticas y gestión de usuarios
 * (listado paginado, búsqueda y activar/desactivar). Solo funciona con rol ADMIN:
 * con otro rol la API responde 403.
 */
(function () {
    'use strict';
    const $ = (id) => document.getElementById(id);
    const TAMANO = 10;
    let token = sessionStorage.getItem('tz_admin_token');
    let pagina = 0;
    let totalPaginas = 1;

    async function api(url, opciones = {}) {
        const res = await fetch(url, {
            ...opciones,
            headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}) }
        });
        let cuerpo = null;
        try { cuerpo = await res.json(); } catch (e) { /* respuesta sin cuerpo */ }
        if (!res.ok) {
            if (res.status === 401) salir();
            throw new Error(cuerpo && cuerpo.message ? cuerpo.message : 'Error ' + res.status);
        }
        return cuerpo;
    }

    function mostrarPanel(mostrar) {
        $('formLogin').classList.toggle('oculto', mostrar);
        $('panel').classList.toggle('oculto', !mostrar);
    }

    function salir() {
        token = null;
        sessionStorage.removeItem('tz_admin_token');
        sessionStorage.removeItem('tz_admin_nombre');
        mostrarPanel(false);
    }

    $('formLogin').addEventListener('submit', async (e) => {
        e.preventDefault();
        $('errorLogin').textContent = '';
        try {
            const r = await api('/api/auth/login', {
                method: 'POST',
                body: JSON.stringify({ email: $('email').value.trim(), password: $('password').value })
            });
            if (r.rol !== 'ADMIN') {
                $('errorLogin').textContent = 'Esta cuenta no tiene permisos de administrador';
                return;
            }
            token = r.token;
            sessionStorage.setItem('tz_admin_token', token);
            sessionStorage.setItem('tz_admin_nombre', r.nombre);
            iniciar();
        } catch (err) {
            $('errorLogin').textContent = err.message;
        }
    });

    $('btnSalir').addEventListener('click', salir);
    $('formBuscar').addEventListener('submit', (e) => { e.preventDefault(); pagina = 0; cargarUsuarios(); });
    $('btnAnterior').addEventListener('click', () => { if (pagina > 0) { pagina--; cargarUsuarios(); } });
    $('btnSiguiente').addEventListener('click', () => { if (pagina < totalPaginas - 1) { pagina++; cargarUsuarios(); } });

    async function cargarEstadisticas() {
        const s = await api('/api/admin/estadisticas');
        $('stUsuarios').textContent = s.usuarios;
        $('stRutas').textContent = s.rutasTotales;
        $('stCurso').textContent = s.rutasEnCurso;
        $('stAlerta').textContent = s.rutasConAlerta;
    }

    async function cargarUsuarios() {
        $('errorPanel').textContent = '';
        try {
            const q = encodeURIComponent($('buscar').value.trim());
            const p = await api(`/api/admin/usuarios?buscar=${q}&pagina=${pagina}&tamano=${TAMANO}`);
            totalPaginas = Math.max(p.totalPaginas, 1);
            $('infoPagina').textContent = `Página ${p.pagina + 1} de ${totalPaginas} (${p.totalElementos})`;
            $('btnAnterior').disabled = pagina === 0;
            $('btnSiguiente').disabled = pagina >= totalPaginas - 1;
            const tbody = $('filas');
            tbody.innerHTML = '';
            p.contenido.forEach(u => {
                const tr = document.createElement('tr');
                [u.id, u.nombre, u.email, u.telefono || '—', u.rol, u.numRutas].forEach(v => {
                    const td = document.createElement('td');
                    td.textContent = v;
                    tr.appendChild(td);
                });
                const tdActivo = document.createElement('td');
                tdActivo.innerHTML = u.activo
                    ? '<span class="etiqueta etiqueta--si">Sí</span>'
                    : '<span class="etiqueta etiqueta--no">No</span>';
                tr.appendChild(tdActivo);
                const tdBoton = document.createElement('td');
                const b = document.createElement('button');
                b.className = 'boton ' + (u.activo ? 'boton--peligro' : 'boton--ok');
                b.textContent = u.activo ? 'Desactivar' : 'Activar';
                b.addEventListener('click', () => cambiarActivo(u));
                tdBoton.appendChild(b);
                tr.appendChild(tdBoton);
                tbody.appendChild(tr);
            });
        } catch (err) {
            $('errorPanel').textContent = err.message;
        }
    }

    async function cambiarActivo(u) {
        const accion = u.activo ? 'desactivar' : 'activar';
        if (!confirm(`¿Seguro que quieres ${accion} la cuenta de ${u.nombre}?`)) return;
        try {
            await api(`/api/admin/usuarios/${u.id}/activo`, {
                method: 'PATCH', body: JSON.stringify({ activo: !u.activo })
            });
            await Promise.all([cargarUsuarios(), cargarEstadisticas()]);
        } catch (err) {
            $('errorPanel').textContent = err.message;
        }
    }

    async function iniciar() {
        $('nombreAdmin').textContent = sessionStorage.getItem('tz_admin_nombre') || '';
        mostrarPanel(true);
        try {
            await Promise.all([cargarEstadisticas(), cargarUsuarios()]);
        } catch (err) {
            $('errorPanel').textContent = err.message;
        }
    }

    if (token) iniciar(); else mostrarPanel(false);
})();
