// ==========================================
// LECHONES UNO POR UNO: destete con pesaje, traslado entre cerdas, muertes
// y estadísticas de cada lote. Usa lo que ya define app.js.
// Los pesos viajan en gramos. En el destete se escriben en kilos, que es como se pesan.
// ==========================================
const CAUSAS_MUERTE = {
    ENFERMEDAD: "Enfermedad", APLASTAMIENTO: "Aplastamiento", DEFORME: "Deforme", ACCIDENTE: "Accidente"
};

function enKilos(gramos) {
    return gramos == null ? "Sin dato" : `${(gramos / 1000).toLocaleString("es-CO", { maximumFractionDigits: 2 })} kg`;
}
function enGramos(gramos) {
    return gramos == null ? "Sin dato" : `${Math.round(gramos).toLocaleString("es-CO")} g`;
}
function nombreLechon(l) {
    return `Cerdo ${l.numero || l.id} de ${l.serialMadre || "madre sin registrar"}`;
}
function detalleLechon(l) {
    const sexo = l.genero === "SIN_DATO" ? "" : `${l.genero.charAt(0)}${l.genero.slice(1).toLowerCase()} · `;
    return `${sexo}al nacer ${l.pesoNacimiento ? enGramos(l.pesoNacimiento) : "sin pesar"}`;
}
async function pedirJson(ruta) {
    const res = await fetch(`${API_URL}${ruta}`);
    if (!res.ok) {
        notificar(`Error: ${await extraerMensajeError(res)}`);
        return null;
    }
    return res.json();
}
/** Envía y devuelve true si salió bien. El botón se bloquea mientras tanto para no guardar dos veces. */
async function enviarJson(metodo, ruta, cuerpo, form) {
    const boton = form.querySelector("[type=submit]");
    if (boton.disabled) return false;
    boton.disabled = true;
    try {
        const res = await fetch(`${API_URL}${ruta}`, {
            method: metodo, headers: { "Content-Type": "application/json" }, body: JSON.stringify(cuerpo)
        });
        if (!res.ok) notificar(await extraerMensajeError(res), "error");
        return res.ok;
    } catch {
        notificar("No se pudo guardar. Revisa la conexión a internet.", "error");
        return false;
    } finally {
        boton.disabled = false;
    }
}

// ---------- Destete ----------
let fechaPartoDestete = null;

async function abrirModalDestete(serial) {
    const [lechones, edicion] = await Promise.all([
        pedirJson(`/cerdas/${encodeURIComponent(serial)}/lactantes`),
        pedirJson(`/cerdas/${encodeURIComponent(serial)}/edicion`)
    ]);
    if (!lechones || !edicion) return;
    if (edicion.partos.length === 0) {
        notificar("⚠️ La cerda no tiene un parto registrado. Agrégalo desde Editar.");
        return;
    }
    fechaPartoDestete = edicion.partos[0].fechaPartoReal;

    actualizarDatalistsGlobales();
    const form = document.getElementById("form-destete");
    form.reset();
    document.getElementById("destete-serial").value = serial;
    document.getElementById("destete-fecha").value = fechaDeHoy();
    document.getElementById("destete-pesos").innerHTML = lechones.length === 0
        ? `<p class="edicion-nota">La cerda no tiene cerdos registrados para pesar. El destete quedará con cero destetados.</p>`
        : lechones.map(l => `
            <label class="fila-peso">
                <span><strong>${esc(nombreLechon(l))}</strong><small>${esc(detalleLechon(l))}</small></span>
                <input type="number" step="any" min="0.5" max="40" inputmode="decimal" placeholder="kg" data-lechon="${l.id}" required>
            </label>`).join("");
    actualizarResumenDestete();
    document.getElementById("modal-destete").classList.remove("hidden");
}

function actualizarResumenDestete() {
    const campos = [...document.querySelectorAll("#destete-pesos input")];
    const kilos = campos.map(c => Number(c.value)).filter(v => v > 0);
    const total = kilos.reduce((a, b) => a + b, 0);
    const fecha = document.getElementById("destete-fecha").value;
    const dias = fecha ? Math.round((Date.parse(fecha) - Date.parse(fechaPartoDestete)) / 86400000) : 0;
    document.getElementById("destete-resumen").textContent =
        `Días de lactancia: ${dias} · Pesados: ${kilos.length} de ${campos.length} · Peso total: ${enKilos(total * 1000)}`
        + (kilos.length ? ` · Promedio: ${enKilos(total * 1000 / kilos.length)}` : "");
}
document.getElementById("form-destete").addEventListener("input", actualizarResumenDestete);

document.getElementById("form-destete").addEventListener("submit", async (e) => {
    e.preventDefault();
    const serial = document.getElementById("destete-serial").value;
    const jaula = normalizarYValidarJaula(document.getElementById("destete-jaula").value, false);
    if (!jaula) return;

    const guardado = await enviarJson("POST", `/cerdas/${encodeURIComponent(serial)}/destete`, {
        fechaDestete: document.getElementById("destete-fecha").value,
        nuevaJaula: jaula,
        observaciones: document.getElementById("destete-obs").value.trim(),
        pesos: [...document.querySelectorAll("#destete-pesos input")].map(c => ({
            lechonId: Number(c.dataset.lechon), peso: Math.round(Number(c.value) * 1000)
        }))
    }, e.target);
    if (!guardado) return;
    cerrarModal("modal-destete");
    mostrarTodasLasCerdasEnFiltro();
    await cargarLotesSilencioso();
    await cargarCerdas();
    notificar(`✅ ${serial} destetada. Quedó vacía y sin banda.`);
});

// ---------- Traslado de cerdos entre cerdas ----------
let lechonesTraslado = [];

async function abrirModalTrasladoLechones(loteId, serialLote) {
    const lechones = await pedirJson(`/lotes/${loteId}/lechones`);
    if (!lechones) return;
    const enLactancia = new Set(cerdasGlobales.filter(c => c.estado === "LACTANCIA").map(c => c.serial));
    lechonesTraslado = lechones.filter(l => !l.destetado && enLactancia.has(l.serialActual));
    if (lechonesTraslado.length === 0) {
        notificar("⚠️ Este lote no tiene cerdos en lactancia para trasladar.");
        return;
    }
    if (enLactancia.size < 2) {
        notificar("⚠️ Hace falta otra cerda en lactancia que reciba los cerdos.");
        return;
    }
    document.getElementById("tl-lote").textContent = serialLote;
    document.getElementById("tl-origen").innerHTML = [...new Set(lechonesTraslado.map(l => l.serialActual))].sort()
        .map(s => `<option value="${esc(s)}">${esc(s)} · ${lechonesTraslado.filter(l => l.serialActual === s).length} cerdos</option>`).join("");
    dibujarTrasladoLechones();
    document.getElementById("modal-traslado-lechones").classList.remove("hidden");
}

function dibujarTrasladoLechones() {
    const origen = document.getElementById("tl-origen").value;
    document.getElementById("tl-cerdos").innerHTML = lechonesTraslado.filter(l => l.serialActual === origen).map(l => `
        <label class="fila-peso">
            <span><strong>${esc(nombreLechon(l))}</strong><small>${esc(detalleLechon(l))}</small></span>
            <input type="checkbox" value="${l.id}">
        </label>`).join("");
    document.getElementById("tl-destino").innerHTML = '<option value="">Escoge la cerda...</option>'
        + cerdasGlobales.filter(c => c.estado === "LACTANCIA" && c.serial !== origen)
            .map(c => `<option value="${esc(c.serial)}">${esc(c.serial)} · ${esc(c.nombreBanda)} · ${esc(c.ubicacion)}</option>`).join("");
}
document.getElementById("tl-origen").addEventListener("change", dibujarTrasladoLechones);

document.getElementById("form-traslado-lechones").addEventListener("submit", async (e) => {
    e.preventDefault();
    const ids = [...document.querySelectorAll("#tl-cerdos input:checked")].map(c => Number(c.value));
    if (ids.length === 0) {
        notificar("⚠️ Escoge los cerdos que se van a trasladar.");
        return;
    }
    const destino = document.getElementById("tl-destino").value;
    if (!await enviarJson("POST", "/lotes/traslado-lechones", { lechonIds: ids, serialDestino: destino }, e.target)) return;
    cerrarModal("modal-traslado-lechones");
    await cargarLotes();
    notificar(`✅ ${ids.length === 1 ? "1 cerdo pasó" : `${ids.length} cerdos pasaron`} a ${destino}.`);
});

// ---------- Muerte de un cerdo ----------
async function abrirModalBajaLechon(loteId, serialLote) {
    const lechones = await pedirJson(`/lotes/${loteId}/lechones`);
    if (!lechones) return;
    document.getElementById("form-baja-lechon").reset();
    document.getElementById("baja-lote-id").value = loteId;
    document.getElementById("baja-lote-info").value = serialLote;

    const selector = document.getElementById("baja-lechon");
    selector.required = lechones.length > 0;
    document.getElementById("baja-lechon-caja").classList.toggle("hidden", lechones.length === 0);
    const porCerda = {};
    lechones.forEach(l => (porCerda[l.serialActual || "Sin madre"] ||= []).push(l));
    selector.innerHTML = '<option value="">Escoge el cerdo...</option>' + Object.keys(porCerda).sort().map(s => `
        <optgroup label="Con ${esc(s)}">${porCerda[s].map(l =>
            `<option value="${l.id}">${esc(nombreLechon(l))} · ${esc(detalleLechon(l))}</option>`).join("")}</optgroup>`).join("");
    document.getElementById("modal-baja-lechon").classList.remove("hidden");
}

document.getElementById("form-baja-lechon").addEventListener("submit", async (e) => {
    e.preventDefault();
    const loteId = document.getElementById("baja-lote-id").value;
    const causa = e.target.querySelector("[name=causa]:checked").value;
    const guardado = await enviarJson("PUT", `/lotes/${loteId}/baja-cerdo`, {
        lechonId: Number(document.getElementById("baja-lechon").value) || null, causa
    }, e.target);
    if (!guardado) return;
    cerrarModal("modal-baja-lechon");
    await cargarLotes();
    await cargarCerdas();
    notificar(`✅ Muerte registrada: ${CAUSAS_MUERTE[causa]}.`);
});

// ---------- Tabla de destetes (la usan el lote y la hoja de la cerda) ----------
function tablaDestetes(destetes, conCerda) {
    const columnas = [conCerda ? "Cerda" : "Lote", "Fecha", "Días de lactancia", "Total destetados", "Peso total",
        "Peso promedio", "Ganancia de peso", "Ganancia por día", "Observación"];
    return `
        <table class="erp-table">
            <thead><tr>${columnas.map(c => `<th>${c}</th>`).join("")}</tr></thead>
            <tbody>${destetes.length === 0 ? `<tr><td colspan="${columnas.length}">Sin destetes registrados.</td></tr>` : destetes.map(d => `
                <tr>
                    <td><strong>${esc(conCerda ? d.serialCerda : d.serialLote || "-")}</strong></td>
                    <td style="white-space:nowrap;">${d.fechaDestete}</td>
                    <td>${d.diasLactancia}</td>
                    <td>${d.totalDestetados}</td>
                    <td>${enKilos(d.pesoTotal)}</td>
                    <td>${enKilos(d.pesoPromedio)}</td>
                    <td>${enKilos(d.gananciaPeso)}</td>
                    <td>${enGramos(d.gananciaPorDia)}</td>
                    <td>${esc(d.observaciones || "-")}</td>
                </tr>`).join("")}</tbody>
        </table>`;
}

// ---------- Estadísticas del lote ----------
async function cargarEstadisticasPorLote() {
    const miConsulta = ++ultimaConsultaEstadisticas;
    const loteId = document.getElementById("est-select-lote").value;
    if (!loteId) return;
    const est = await pedirJson(`/estadisticas/lote/${loteId}`);
    if (!est || miConsulta !== ultimaConsultaEstadisticas) return;
    destruirGraficasPrevias();

    const kpi = (nombre, valor) => `<div class="kpi-card"><span>${nombre}</span><strong>${valor}</strong></div>`;
    const cerdas = [...new Set(est.destetes.map(d => d.serialCerda))].sort();
    document.getElementById("resultado-estadisticas").innerHTML = `
        <div class="card" style="margin-bottom:1.5rem;">
            <h2>🐽 ${esc(est.serialLote)} · ${esc(est.nombreBanda)}</h2>
            <p><strong>Estado:</strong> ${esc(est.estado)} · <strong>Ubicación:</strong> ${esc(est.ubicacion)}</p>
        </div>
        <div class="kpi-grid">
            ${kpi("Lechones vivos", est.cerdosVivos)}
            ${kpi("Gasto total del lote", formatearDinero(est.costoTotal))}
            ${kpi("Costo por cerdo", formatearDinero(est.costoPorCerdo))}
        </div>
        <h3 class="est-titulo">⚖️ Pesos del lote</h3>
        <div class="kpi-grid">
            ${kpi("Nacimiento, peso total", est.nacimiento.pesados ? enKilos(est.nacimiento.pesoTotal) : "Sin pesar")}
            ${kpi("Nacimiento, promedio", est.nacimiento.pesados ? enGramos(est.nacimiento.pesoPromedio) : "Sin pesar")}
            ${kpi("Destete, peso total", est.destete.pesados ? enKilos(est.destete.pesoTotal) : "Sin pesar")}
            ${kpi("Destete, promedio", est.destete.pesados ? enKilos(est.destete.pesoPromedio) : "Sin pesar")}
        </div>
        <div class="table-wrapper">
            <h3>🐽 Destetes</h3>
            <div class="est-filtros">
                <label>Cerda<select id="fd-cerda"><option value="">Todas</option>${cerdas.map(s => `<option>${esc(s)}</option>`).join("")}</select></label>
                <label>Destete desde<input type="date" id="fd-desde"></label>
                <label>Hasta<input type="date" id="fd-hasta"></label>
            </div>
            <p id="fd-resumen" class="edicion-nota"></p>
            <div id="fd-tabla"></div>
        </div>
        <h3 class="est-titulo">Muertes por causa</h3>
        <div class="kpi-grid">${Object.entries(est.muertesPorCausa).map(([c, n]) => kpi(CAUSAS_MUERTE[c], n)).join("")}</div>
        <div class="charts-grid">
            <div class="chart-box"><h4>📊 Nacidos vivos y muertos por madre</h4><canvas id="chart-lote-madres"></canvas></div>
        </div>`;

    const filtrar = () => {
        const [cerda, desde, hasta] = ["fd-cerda", "fd-desde", "fd-hasta"].map(id => document.getElementById(id).value);
        const lista = est.destetes.filter(d => (!cerda || d.serialCerda === cerda)
            && (!desde || d.fechaDestete >= desde) && (!hasta || d.fechaDestete <= hasta));
        const total = lista.reduce((s, d) => s + d.totalDestetados, 0);
        const peso = lista.reduce((s, d) => s + Number(d.pesoTotal), 0);
        document.getElementById("fd-resumen").textContent = total === 0 ? ""
            : `Total destetados: ${total} · Peso total: ${enKilos(peso)} · Peso promedio: ${enKilos(peso / total)}`;
        document.getElementById("fd-tabla").innerHTML = tablaDestetes(lista, true);
    };
    document.querySelectorAll(".est-filtros select, .est-filtros input").forEach(c => c.addEventListener("change", filtrar));
    filtrar();

    if (typeof Chart !== "undefined" && est.madres.length > 0) {
        chartInstancia1 = new Chart(document.getElementById("chart-lote-madres"), {
            type: "bar",
            data: {
                labels: est.madres.map(m => m.serial),
                datasets: [
                    { label: "Nacidos vivos", data: est.madres.map(m => m.nacidosVivos), backgroundColor: "#16a34a" },
                    { label: "Muertos", data: est.madres.map(m => m.muertos), backgroundColor: "#dc2626" }
                ]
            },
            options: { responsive: true }
        });
    }
}
