// El frontend lo sirve el mismo Spring Boot, así que la API está en la misma dirección.
// Funciona igual en tu PC (http://localhost:8080) y desplegado en internet.
const API_URL = "/api";

// Si la sesión vence (401), cualquier petición manda a la pantalla de inicio de sesión.
const fetchOriginal = window.fetch.bind(window);
window.fetch = async (...args) => {
    const respuesta = await fetchOriginal(...args);
    if (respuesta.status === 401) {
        window.location.replace("/frontend/login.html");
        // Promesa que nunca termina: la página ya se está yendo al login.
        return new Promise(() => {});
    }
    return respuesta;
};

async function cerrarSesion() {
    const seguro = await confirmar({
        titulo: "Cerrar sesión",
        mensaje: "¿Cerrar sesión en este dispositivo?",
        textoAceptar: "Cerrar sesión"
    });
    if (!seguro) return;
    await fetchOriginal(`${API_URL}/auth/logout`, { method: "POST" });
    window.location.replace("/frontend/login.html");
}
let cerdasGlobales = [];
let bandasGlobales = [];
let lotesGlobales = [];
let eventosCalendarioGlobales = [];
let fechaCalendarioActual = new Date();
let chartInstancia1 = null;
let chartInstancia2 = null;

document.addEventListener("DOMContentLoaded", async () => {
    await cargarBandas();
    await cargarLotesSilencioso();
    await cargarCerdas();
});

async function extraerMensajeError(res) {
    try {
        const data = await res.json();
        return data.message || data.error || `Error HTTP ${res.status}`;
    } catch {
        return `Error HTTP ${res.status}`;
    }
}

// Evita que un texto escrito por el usuario (ej. una descripción con < o ") rompa el HTML.
function esc(texto) {
    return String(texto ?? "")
        .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;").replace(/'/g, "&#39;");
}

function formatearDinero(valor) {
    return Number(valor || 0).toLocaleString("es-CO", { style: "currency", currency: "COP", maximumFractionDigits: 0 });
}

function normalizarClaveBusqueda(texto) {
    return (texto || "").toUpperCase().replace(/[\s\-_]+/g, "");
}

function formatearFechaConDiaSemana(fechaIso) {
    if (!fechaIso) return "-";
    const [anio, mes, dia] = fechaIso.split("-").map(Number);
    const fechaLocal = new Date(anio, mes - 1, dia);

    const textoLargo = new Intl.DateTimeFormat("es-CO", {
        weekday: "long",
        day: "numeric",
        month: "long",
        year: "numeric"
    }).format(fechaLocal);

    const capitalizado = textoLargo.charAt(0).toUpperCase() + textoLargo.slice(1);
    return `${capitalizado} (${fechaIso})`;
}

function mostrarTodasLasCerdasEnFiltro() {
    document.getElementById("filtro-estado").value = "TODOS";
    document.getElementById("filtro-serial").value = "";
    document.getElementById("filtro-cerda-select").value = "";
}

function mostrarEstimadoParto(inputFechaId, contenedorId) {
    const fechaVal = document.getElementById(inputFechaId).value;
    const caja = document.getElementById(contenedorId);
    if (!fechaVal || !caja) return;

    const [anio, mes, dia] = fechaVal.split("-").map(Number);
    const fecha = new Date(anio, mes - 1, dia);
    fecha.setDate(fecha.getDate() + 114);

    const yyyy = fecha.getFullYear();
    const mm = String(fecha.getMonth() + 1).padStart(2, "0");
    const dd = String(fecha.getDate()).padStart(2, "0");
    caja.textContent = `📅 Parto aprox. (+114 días): ${formatearFechaConDiaSemana(`${yyyy}-${mm}-${dd}`)}`;
}

// ==========================================
// 1. MENÚ DESPLEGABLE Y NAVEGACIÓN
// ==========================================
function esPantallaPequena() {
    return window.matchMedia("(max-width: 768px)").matches;
}

function toggleMenuIzquierdo() {
    const body = document.getElementById("app-body");
    // En celular el menú se superpone; en computador se colapsa a un lado.
    body.classList.toggle(esPantallaPequena() ? "menu-abierto-movil" : "menu-colapsado");
}

function togglePanelFiltros() {
    document.getElementById("panel-filtros-desplegable").classList.toggle("hidden");
}

function mostrarSeccion(seccion, botonClick) {
    document.querySelectorAll(".nav-btn").forEach(btn => btn.classList.remove("active"));
    if (botonClick) botonClick.classList.add("active");

    const secciones = ["calendario", "cerdas", "lotes", "estadisticas", "inventario", "gastos", "papelera"];
    secciones.forEach(s => document.getElementById(`sec-${s}`).classList.toggle("hidden", s !== seccion));

    const esCerdas = seccion === "cerdas";
    document.getElementById("btn-trasladar-cerda").classList.toggle("hidden", !esCerdas);
    document.getElementById("btn-crear-banda").classList.toggle("hidden", !esCerdas);
    document.getElementById("btn-accion-principal").classList.toggle("hidden", !esCerdas);

    const titulos = {
        calendario: "Calendario y Horario Biológico",
        cerdas: "Control de Cerdas y Bandas",
        lotes: "Lotes de Lechones, Cuido y Procesos",
        estadisticas: "Estadísticas por Bandas, Lotes y Cerda",
        inventario: "Inventario y Simulador de Consumo",
        gastos: "Control de Gastos Operativos",
        papelera: "Papelera de Cerdas"
    };
    document.getElementById("titulo-seccion").textContent = titulos[seccion];

    if (seccion === "calendario") cargarEventosCalendario();
    if (seccion === "lotes") cargarLotes();
    if (seccion === "estadisticas") {
        actualizarSelectoresEstadisticas();
        cambiarModoEstadistica("BANDAS");
    }
    if (seccion === "inventario") cargarInventario();
    if (seccion === "papelera") cargarPapelera();

    // En el celular, el menú se cierra solo después de elegir una sección.
    document.getElementById("app-body").classList.remove("menu-abierto-movil");
}

function irAEstadisticasCerda(serial) {
    const navEst = document.querySelectorAll(".nav-btn")[3];
    mostrarSeccion("estadisticas", navEst);
    cambiarModoEstadistica("CERDAS");
    document.getElementById("est-select-cerda").value = serial;
    document.getElementById("est-input-cerda").value = serial;
    cargarEstadisticasPorCerda();
}

function irAEstadisticasLote(loteId) {
    const navEst = document.querySelectorAll(".nav-btn")[3];
    mostrarSeccion("estadisticas", navEst);
    cambiarModoEstadistica("LOTES");
    document.getElementById("est-select-lote").value = loteId;
    cargarEstadisticasPorLote();
}

// ==========================================
// 2. GESTIÓN DE BANDAS AUTOMÁTICAS Y FILTROS
// ==========================================
async function cargarBandas() {
    try {
        const res = await fetch(`${API_URL}/bandas`);
        if (!res.ok) return;
        bandasGlobales = await res.json();

        const selectModal = document.getElementById("bandaId");
        const selectConsumo = document.getElementById("consumo-bandaId");
        const selectReceloBanda = document.getElementById("recelo-nueva-banda");
        const selectTrasladoBanda = document.getElementById("tg-nueva-banda");
        const filtroDiv = document.getElementById("filtro-bandas");

        selectModal.innerHTML = '<option value="">Seleccione una Banda...</option>';
        selectConsumo.innerHTML = '<option value="">Seleccione Banda...</option>';
        selectReceloBanda.innerHTML = '<option value="">Seleccione nueva Banda...</option>';
        selectTrasladoBanda.innerHTML = '<option value="">Seleccione nueva Banda...</option>';

        filtroDiv.innerHTML = `
            <label class="banda-chip">
                <input type="checkbox" id="chk-todas-bandas" value="TODAS" checked onchange="seleccionarTodasBandas(this)"> Todas las Bandas
            </label>`;

        bandasGlobales.forEach(b => {
            const optionHtml = `<option value="${b.id}">${b.nombreBanda}</option>`;
            selectModal.innerHTML += optionHtml;
            selectConsumo.innerHTML += optionHtml;
            selectReceloBanda.innerHTML += optionHtml;
            selectTrasladoBanda.innerHTML += optionHtml;

            filtroDiv.innerHTML += `
                <label class="banda-chip">
                    <input type="checkbox" class="chk-banda" value="${b.id}" onchange="aplicarFiltrosCerdas()"> ${b.nombreBanda}
                </label>`;
        });

        actualizarSelectoresEstadisticas();
    } catch (error) {
        console.error("Error cargando bandas:", error);
    }
}

async function crearBandaAutomatica() {
    try {
        const res = await fetch(`${API_URL}/bandas`, { method: "POST" });
        if (!res.ok) {
            notificar(`Error creando banda: ${await extraerMensajeError(res)}`);
            return;
        }
        const nueva = await res.json();
        await cargarBandas();
        notificar(`✅ ${nueva.nombreBanda} creada automáticamente.`);
    } catch (error) {
        console.error("Error creando banda:", error);
    }
}

function seleccionarTodasBandas(chkTodas) {
    if (chkTodas.checked) {
        document.querySelectorAll(".chk-banda").forEach(chk => chk.checked = false);
        aplicarFiltrosCerdas();
    }
}

function seleccionarCerdaFiltro(valorSerial) {
    document.getElementById("filtro-serial").value = valorSerial;
    aplicarFiltrosCerdas();
}

function aplicarFiltrosCerdas() {
    const chkTodas = document.getElementById("chk-todas-bandas");
    const bandasSeleccionadas = Array.from(document.querySelectorAll(".chk-banda:checked")).map(chk => Number(chk.value));
    const claveBuscada = normalizarClaveBusqueda(document.getElementById("filtro-serial").value);
    const estadoFiltro = document.getElementById("filtro-estado").value;

    chkTodas.checked = bandasSeleccionadas.length === 0;
    const setBandas = new Set(bandasSeleccionadas);

    const filtradas = cerdasGlobales.filter(c => {
        const cumpleBanda = setBandas.size === 0 || setBandas.has(c.bandaId);
        const claveCerda = normalizarClaveBusqueda(c.serial);
        const cumpleSerial = !claveBuscada || claveCerda.includes(claveBuscada);
        const cumpleEstado = estadoFiltro === "TODOS" || c.estado === estadoFiltro;
        return cumpleBanda && cumpleSerial && cumpleEstado;
    });

    document.getElementById("contador-cerdas").textContent = `Mostrando ${filtradas.length} de ${cerdasGlobales.length} cerdas`;
    renderizarCerdas(filtradas);
}

// ==========================================
// 3. AUTOCOMPLETADO Y VALIDACIÓN DE CORRALES Y PARIDERAS
// ==========================================
function obtenerSetUbicacionesOcupadas() {
    const ocupados = new Set();
    cerdasGlobales.forEach(c => {
        const u = c.ubicacion.toUpperCase().trim();
        ocupados.add(u);
        ocupados.add(u.replace(/\s+/g, ""));
    });
    lotesGlobales.forEach(l => {
        const u = l.corralUbicacion.toUpperCase().trim();
        ocupados.add(u);
        ocupados.add(u.replace(/\s+/g, ""));
    });
    return ocupados;
}

function actualizarDatalistsGlobales() {
    const ocupados = obtenerSetUbicacionesOcupadas();
    let opcionesCorrales = "";
    let opcionesParideras = "";

    for (let i = 1; i <= 200; i++) {
        const nombre = `CORRAL ${i}`;
        if (!ocupados.has(nombre) && !ocupados.has(`CORRAL${i}`)) {
            opcionesCorrales += `<option value="${nombre}">Libre</option>`;
        }
    }

    for (let j = 1; j <= 40; j++) {
        const nombreP = `PARIDERA ${j}`;
        if (!ocupados.has(nombreP) && !ocupados.has(`PARIDERA${j}`)) {
            opcionesParideras += `<option value="${nombreP}">Libre</option>`;
        }
    }

    document.getElementById("dl-corrales-solo").innerHTML = opcionesCorrales;
    document.getElementById("dl-parideras-solo").innerHTML = opcionesParideras;
    document.getElementById("dl-corrales-con-parideras").innerHTML = opcionesCorrales + opcionesParideras;

    document.getElementById("dl-seriales-cerdas").innerHTML = cerdasGlobales
        .map(c => `<option value="${c.serial}">${c.nombreBanda} · ${c.estado} (${c.ubicacion})</option>`)
        .join("");

    const selFiltroCerda = document.getElementById("filtro-cerda-select");
    if (selFiltroCerda) {
        const previo = selFiltroCerda.value;
        selFiltroCerda.innerHTML = '<option value="">Todas las Cerdas</option>' +
            cerdasGlobales.map(c => `<option value="${c.serial}">${c.serial} · ${c.nombreBanda} (${c.ubicacion})</option>`).join("");
        if (previo) selFiltroCerda.value = previo;
    }

    const selTrasladoCerda = document.getElementById("tg-serial");
    if (selTrasladoCerda) {
        selTrasladoCerda.innerHTML = cerdasGlobales.length === 0
            ? '<option value="">No hay cerdas registradas</option>'
            : cerdasGlobales.map(c => `<option value="${c.serial}">${c.serial} · ${c.nombreBanda} (${c.ubicacion})</option>`).join("");
    }

    actualizarSelectoresEstadisticas();
}

function actualizarSelectoresEstadisticas() {
    const selBanda = document.getElementById("est-select-banda");
    if (selBanda) {
        const previo = selBanda.value;
        selBanda.innerHTML = '<option value="TODAS">🌐 Todas las Bandas (Vista General)</option>' +
            bandasGlobales.map(b => `<option value="${b.id}">${b.nombreBanda}</option>`).join("");
        if (previo) selBanda.value = previo;
    }

    const selLote = document.getElementById("est-select-lote");
    if (selLote) {
        const previo = selLote.value;
        selLote.innerHTML = '<option value="">Seleccione un Lote...</option>' +
            lotesGlobales.map(l => `<option value="${l.id}">${l.serialLote} · ${l.nombreBanda} (${l.estado || "ABIERTO"})</option>`).join("");
        if (previo) selLote.value = previo;
    }

    const selCerda = document.getElementById("est-select-cerda");
    if (selCerda) {
        const previo = selCerda.value;
        selCerda.innerHTML = '<option value="">Seleccione una Cerda...</option>' +
            cerdasGlobales.map(c => `<option value="${c.serial}">${c.serial} · ${c.nombreBanda} (${c.ubicacion})</option>`).join("");
        if (previo) selCerda.value = previo;
    }
}

function normalizarYValidarCorral(valorCrudo, permitirParideras = false) {
    let val = valorCrudo.trim().toUpperCase();
    if (/^\d+$/.test(val)) val = `CORRAL ${val}`;
    else if (/^CORRAL\d+$/.test(val)) val = val.replace("CORRAL", "CORRAL ");
    else if (/^PARIDERA\d+$/.test(val)) val = val.replace("PARIDERA", "PARIDERA ");

    const matchCorral = val.match(/^CORRAL (\d+)$/);
    const matchParidera = val.match(/^PARIDERA (\d+)$/);

    const esCorralValido = matchCorral && Number(matchCorral[1]) >= 1 && Number(matchCorral[1]) <= 200;
    const esParideraValida = permitirParideras && matchParidera && Number(matchParidera[1]) >= 1 && Number(matchParidera[1]) <= 40;

    if (!esCorralValido && !esParideraValida) {
        notificar(permitirParideras
            ? "⚠️ Ubicación inválida. Escriba o elija entre CORRAL 1..200 o PARIDERA 1..40."
            : "⚠️ Corral inválido. Escriba o elija entre CORRAL 1 y CORRAL 200.");
        return null;
    }

    const ocupados = obtenerSetUbicacionesOcupadas();
    if (ocupados.has(val) || ocupados.has(val.replace(/\s+/g, ""))) {
        notificar(`⛔ ${val} ya se encuentra ocupado. Por favor elija otro.`);
        return null;
    }
    return val;
}

function normalizarYValidarParidera(valorCrudo) {
    let val = valorCrudo.trim().toUpperCase();
    if (/^\d+$/.test(val)) val = `PARIDERA ${val}`;
    else if (/^PARIDERA\d+$/.test(val)) val = val.replace("PARIDERA", "PARIDERA ");

    const match = val.match(/^PARIDERA (\d+)$/);
    if (!match || Number(match[1]) < 1 || Number(match[1]) > 40) {
        notificar("⚠️ Paridera inválida. Escriba o elija entre PARIDERA 1 y PARIDERA 40.");
        return null;
    }

    const ocupados = obtenerSetUbicacionesOcupadas();
    if (ocupados.has(val) || ocupados.has(val.replace(/\s+/g, ""))) {
        notificar(`⛔ ${val} ya se encuentra ocupada. Elija otra paridera.`);
        return null;
    }
    return val;
}

// ==========================================
// 4. CERDAS: FLUJO SECUENCIAL ESTRICTO Y REGISTRO DINÁMICO POR ESTADO
// ==========================================
async function cargarCerdas() {
    try {
        const res = await fetch(`${API_URL}/cerdas`);
        if (!res.ok) return;
        cerdasGlobales = await res.json();
        actualizarDatalistsGlobales();
        aplicarFiltrosCerdas();
    } catch (error) {
        console.error("Error cargando cerdas:", error);
    }
}

function calcularDiasTranscurridos(fechaStr) {
    if (!fechaStr) return 0;
    const [anio, mes, dia] = fechaStr.split("-").map(Number);
    const inicio = new Date(anio, mes - 1, dia);
    const hoy = new Date();
    hoy.setHours(0, 0, 0, 0);
    return Math.max(0, Math.floor((hoy - inicio) / (1000 * 60 * 60 * 24)));
}

function renderizarCerdas(lista) {
    const contenedor = document.getElementById("grid-cerdas");
    contenedor.innerHTML = "";

    if (lista.length === 0) {
        contenedor.innerHTML = "<p>No hay cerdas registradas para el filtro seleccionado.</p>";
        return;
    }

    lista.forEach(c => {
        let controlesCiclo = "";
        const recelos = c.recelosValidados ?? 0;

        if (c.estado === "VACIA") {
            controlesCiclo = `
                <button class="btn-warning" onclick="abrirModalProducto('${c.serial}', 'iniciar-producto')">
                    💊 Aplicar Producto Oral
                </button>`;
        } else if (c.estado === "CON_PRODUCTO") {
            const diasProd = calcularDiasTranscurridos(c.fechaInicioProducto);
            controlesCiclo = `
                <p style="margin-top:0.5rem; font-size:0.85rem;"><strong>Inicio producto:</strong> ${c.fechaInicioProducto || "Hoy"} (${diasProd} días)</p>
                <button class="btn-danger" onclick="abrirModalProducto('${c.serial}', 'detener-producto')">
                    🛑 Dejar Producto (Entrar en Calor)
                </button>`;
        } else if (c.estado === "EN_CALOR") {
            const diasCalor = calcularDiasTranscurridos(c.fechaInicioCalor);
            controlesCiclo = `
                <p style="margin-top:0.5rem; font-size:0.85rem;"><strong>En calor desde:</strong> ${c.fechaInicioCalor || "Hoy"} (${diasCalor} días)</p>
                <button class="btn-primary" style="width:100%; margin-top:0.5rem;" onclick="abrirModalInseminacion('${c.serial}')">
                    💉 Registrar Inseminación
                </button>
                <button class="btn-secondary" style="width:100%; margin-top:0.4rem; font-size:0.8rem;" onclick="ejecutarAccionDirectaCerda('${c.serial}', 'cancelar-calor')">
                    ↩️ Deshacer Calor (Error)
                </button>`;
        } else if (c.estado === "INSEMINADA") {
            controlesCiclo = `
                <button class="btn-primary" style="width:100%; margin-top:0.5rem;" onclick="abrirModalRecelo('${c.serial}', 1)">
                    🔍 Validar Recelo 1 (Día 19)
                </button>`;
        } else if (c.estado === "GESTACION") {
            const enParidera = c.ubicacion.toUpperCase().startsWith("PARIDERA");
            if (recelos < 2) {
                controlesCiclo = `
                    <button class="btn-primary" style="width:100%; margin-top:0.5rem;" onclick="abrirModalRecelo('${c.serial}', 2)">
                        🔍 Validar Recelo 2 (Día 39)
                    </button>`;
            } else if (!enParidera) {
                controlesCiclo = `
                    <button class="btn-warning" onclick="abrirModalTraslado('${c.serial}')">
                        🏥 Trasladar a Paridera (Día 110)
                    </button>`;
            } else {
                controlesCiclo = `
                    <button class="btn-info" onclick="abrirModalParto('${c.serial}', ${c.bandaId})">
                        🐖 Registrar Parto
                    </button>`;
            }
        } else if (c.estado === "LACTANCIA") {
            controlesCiclo = `
                <button class="btn-primary" style="width:100%; margin-top:0.5rem;" onclick="abrirModalDestete('${c.serial}')">
                    🐽 Destetar (Pasar a Corral)
                </button>`;
        }

        const infoPartoEstimado = c.fechaPartoEstimado
            ? `<p style="font-size:0.85rem; color:#065f46; margin-top:0.35rem;"><strong>📅 Parto Estimado:</strong> ${formatearFechaConDiaSemana(c.fechaPartoEstimado)}</p>`
            : "";

        contenedor.innerHTML += `
            <div class="card">
                <div class="card-header-flex">
                    <h3>${esc(c.serial)}</h3>
                    <button class="btn-delete-icon" onclick="eliminarCerda('${c.serial}')" title="Enviar a la papelera">🗑️ Eliminar</button>
                </div>
                <p><strong>Ubicación:</strong> ${esc(c.ubicacion)}</p>
                <p><strong>Banda:</strong> ${esc(c.nombreBanda)}</p>
                ${infoPartoEstimado}
                <span class="badge">${c.estado}</span>
                ${controlesCiclo}
                <button class="btn-outline-stats" onclick="irAEstadisticasCerda('${c.serial}')">
                    📊 Ver Estadísticas e Historial
                </button>
            </div>`;
    });
}

// ==========================================
// FORMULARIO DINÁMICO DE NUEVA CERDA (TODOS LOS ESTADOS)
// ==========================================
function actualizarCamposDinamicosNuevaCerda() {
    const estado = document.getElementById("estado").value;

    document.getElementById("nc-box-producto").classList.toggle("hidden", estado !== "CON_PRODUCTO");
    document.getElementById("nc-box-calor").classList.toggle("hidden", estado !== "EN_CALOR");
    document.getElementById("nc-box-inseminacion").classList.toggle("hidden", estado !== "INSEMINADA" && estado !== "GESTACION");
    document.getElementById("nc-gestacion-recelo-box").classList.toggle("hidden", estado !== "GESTACION");
    document.getElementById("nc-box-parto").classList.toggle("hidden", estado !== "LACTANCIA");
}

function abrirModalNuevaCerda() {
    actualizarDatalistsGlobales();
    document.getElementById("form-cerda").reset();
    document.getElementById("nc-fecha-producto").valueAsDate = new Date();
    document.getElementById("nc-fecha-calor").valueAsDate = new Date();
    document.getElementById("nc-ins-fecha").valueAsDate = new Date();
    mostrarEstimadoParto("nc-ins-fecha", "nc-estimado-parto");
    document.getElementById("nc-parto-fecha").valueAsDate = new Date();
    document.getElementById("nc-parto-crias-container").innerHTML = "";
    actualizarCamposDinamicosNuevaCerda();
    document.getElementById("modal-cerda").classList.remove("hidden");
}

document.getElementById("form-cerda").addEventListener("submit", async (e) => {
    e.preventDefault();
    const serial = document.getElementById("serial").value.trim().toUpperCase();
    const ubicacionValidada = normalizarYValidarCorral(document.getElementById("ubicacion").value, true);
    if (!ubicacionValidada) return;

    const estadoElegido = document.getElementById("estado").value;
    const bandaId = Number(document.getElementById("bandaId").value);
    if (!bandaId) {
        notificar("⚠️ Seleccione una Banda.");
        return;
    }

    if (estadoElegido === "CON_PRODUCTO" && !document.getElementById("nc-fecha-producto").value) {
        notificar("⚠️ Indica la fecha en que empezó a aplicarse el producto.");
        return;
    }
    if (estadoElegido === "EN_CALOR" && !document.getElementById("nc-fecha-calor").value) {
        notificar("⚠️ Indica la fecha en que entró en calor.");
        return;
    }
    if (estadoElegido === "INSEMINADA" || estadoElegido === "GESTACION") {
        if (!document.getElementById("nc-ins-fecha").value || !document.getElementById("nc-ins-encargado").value.trim()) {
            notificar("⚠️ Completa la fecha de inseminación y el trabajador responsable.");
            return;
        }
    }
    let datosCriasParto = null;
    if (estadoElegido === "LACTANCIA") {
        if (!document.getElementById("nc-parto-fecha").value) {
            notificar("⚠️ Indica la fecha real del parto.");
            return;
        }
        datosCriasParto = recolectarCriasDesdeContenedor("nc-parto-crias-container");
        if (!datosCriasParto) {
            notificar("⚠️ Ingresa la cantidad total de hijos y llena el formulario de cada cría.");
            return;
        }
    }

    // Todo se envía en UNA sola petición. Si algo falla, el servidor no guarda nada a medias
    // (antes eran varias peticiones seguidas y una cerda podía quedar creada sin su inseminación).
    const payload = {
        serial: serial,
        ubicacion: ubicacionValidada,
        bandaId: bandaId,
        estadoActual: estadoElegido
    };

    if (estadoElegido === "CON_PRODUCTO") {
        payload.fechaInicioProducto = document.getElementById("nc-fecha-producto").value;
    } else if (estadoElegido === "EN_CALOR") {
        payload.fechaInicioCalor = document.getElementById("nc-fecha-calor").value;
    } else if (estadoElegido === "INSEMINADA" || estadoElegido === "GESTACION") {
        const costoTexto = document.getElementById("nc-ins-costo").value;
        payload.inseminacion = {
            serialCerda: serial,
            fechaInseminacion: document.getElementById("nc-ins-fecha").value,
            horario: document.getElementById("nc-ins-horario").value,
            encargado: document.getElementById("nc-ins-encargado").value.trim(),
            tipoSemen: document.getElementById("nc-ins-semen").value,
            costoInseminacion: costoTexto === "" ? null : Number(costoTexto)
        };
        if (estadoElegido === "GESTACION") {
            payload.recelosValidados = Number(document.getElementById("nc-recelos-validados").value) || 1;
        }
    } else if (estadoElegido === "LACTANCIA") {
        payload.parto = {
            serialCerda: serial,
            bandaId: bandaId,
            fechaPartoReal: document.getElementById("nc-parto-fecha").value,
            nacidosVivos: datosCriasParto.vivos,
            nacidosMuertos: datosCriasParto.muertos,
            sacrificados: datosCriasParto.sacrificados,
            momias: datosCriasParto.momias,
            pesoPromedioNacimiento: datosCriasParto.pesoPromedioNacimiento,
            observaciones: document.getElementById("nc-parto-obs").value.trim(),
            crias: datosCriasParto.crias
        };
    }

    const resRegistro = await fetch(`${API_URL}/cerdas/registro-completo`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
    });
    if (!resRegistro.ok) {
        notificar(`No se registró la cerda: ${await extraerMensajeError(resRegistro)}`);
        return;
    }

    cerrarModal("modal-cerda");
    e.target.reset();
    document.getElementById("nc-parto-crias-container").innerHTML = "";
    mostrarTodasLasCerdasEnFiltro();
    await cargarLotesSilencioso();
    await cargarCerdas();
});

// Modal Traslado Jaula / Banda (desde barra superior)
function abrirModalTrasladoGeneral() {
    if (cerdasGlobales.length === 0) {
        notificar("⚠️ Primero debes registrar al menos una cerda.");
        return;
    }
    actualizarDatalistsGlobales();
    document.getElementById("tg-tipo").value = "JAULA";
    document.getElementById("tg-nueva-jaula").value = "";
    toggleCamposTrasladoGeneral();
    document.getElementById("modal-traslado-general").classList.remove("hidden");
}

function toggleCamposTrasladoGeneral() {
    const tipo = document.getElementById("tg-tipo").value;
    document.getElementById("tg-box-jaula").classList.toggle("hidden", tipo !== "JAULA");
    document.getElementById("tg-box-banda").classList.toggle("hidden", tipo !== "BANDA");
}

document.getElementById("form-traslado-general").addEventListener("submit", async (e) => {
    e.preventDefault();
    const serial = document.getElementById("tg-serial").value;
    const tipo = document.getElementById("tg-tipo").value;

    if (!serial) return;

    if (tipo === "JAULA") {
        const nuevaUbicacion = normalizarYValidarCorral(document.getElementById("tg-nueva-jaula").value, true);
        if (!nuevaUbicacion) return;
        const res = await fetch(`${API_URL}/cerdas/${encodeURIComponent(serial)}/trasladar?nuevaUbicacion=${encodeURIComponent(nuevaUbicacion)}`, {
            method: "PUT"
        });
        if (!res.ok) {
            notificar(`Error trasladando de jaula: ${await extraerMensajeError(res)}`);
            return;
        }
    } else {
        const nuevaBandaId = document.getElementById("tg-nueva-banda").value;
        if (!nuevaBandaId) {
            notificar("⚠️ Seleccione la nueva Banda.");
            return;
        }
        const res = await fetch(`${API_URL}/cerdas/${encodeURIComponent(serial)}/cambiar-banda?nuevaBandaId=${encodeURIComponent(nuevaBandaId)}`, {
            method: "PUT"
        });
        if (!res.ok) {
            notificar(`Error trasladando de banda: ${await extraerMensajeError(res)}`);
            return;
        }
    }

    cerrarModal("modal-traslado-general");
    await cargarCerdas();
});

async function eliminarCerda(serial) {
    const seguro = await confirmar({
        titulo: `¿Enviar ${serial} a la papelera?`,
        mensaje: "Podrás restaurarla durante 15 días desde la sección \"Papelera\".\nDespués se borrará definitivamente con todo su historial.",
        textoAceptar: "Enviar a la papelera",
        peligro: true
    });
    if (!seguro) return;
    const res = await fetch(`${API_URL}/cerdas/${encodeURIComponent(serial)}`, { method: "DELETE" });
    if (!res.ok) {
        notificar(`No se pudo enviar a la papelera: ${await extraerMensajeError(res)}`);
        return;
    }
    await cargarLotesSilencioso();
    await cargarCerdas();
}

// ==========================================
// PAPELERA (borrado definitivo automático a los 15 días)
// ==========================================
async function cargarPapelera() {
    const contenedor = document.getElementById("lista-papelera");
    const res = await fetch(`${API_URL}/cerdas/papelera`);
    if (!res.ok) {
        contenedor.innerHTML = `<p>No se pudo cargar la papelera: ${esc(await extraerMensajeError(res))}</p>`;
        return;
    }
    const cerdas = await res.json();
    if (cerdas.length === 0) {
        contenedor.innerHTML = "<p>La papelera está vacía.</p>";
        return;
    }

    contenedor.innerHTML = cerdas.map(c => {
        const diasRestantes = Math.max(0, 15 - calcularDiasTranscurridos(c.fechaEliminacion));
        return `
            <div class="card" style="border-left-color: var(--danger);">
                <h3>${esc(c.serial)}</h3>
                <p><strong>Banda:</strong> ${esc(c.nombreBanda)} · <strong>Estado:</strong> ${esc(c.estado)}</p>
                <p><strong>Ubicación anterior:</strong> ${esc(c.ubicacion)}</p>
                <p><strong>Enviada a la papelera:</strong> ${esc(c.fechaEliminacion)}</p>
                <p style="color:var(--danger); font-weight:700;">Se borra definitivamente en ${diasRestantes} día(s) (${esc(c.fechaBorradoDefinitivo)})</p>
                <button class="btn-primary" style="width:100%; margin-top:0.5rem;" onclick="restaurarCerda('${c.serial}')">↩️ Restaurar</button>
                <button class="btn-danger" onclick="eliminarCerdaDefinitivo('${c.serial}')">🗑️ Borrar ya (no se puede deshacer)</button>
            </div>`;
    }).join("");
}

async function restaurarCerda(serial, nuevaUbicacion = null) {
    let url = `${API_URL}/cerdas/${encodeURIComponent(serial)}/restaurar`;
    if (nuevaUbicacion) url += `?nuevaUbicacion=${encodeURIComponent(nuevaUbicacion)}`;

    const res = await fetch(url, { method: "PUT" });
    if (!res.ok) {
        const mensaje = await extraerMensajeError(res);
        // Si otra cerda ocupó su corral mientras estaba en la papelera, se pide uno nuevo.
        if (mensaje.includes("ocupada")) {
            const otra = await pedirTexto({
                titulo: "Ubicación ocupada",
                mensaje: `${mensaje}\n\nEscribe la nueva ubicación para ${serial}:`,
                placeholder: "Ej: CORRAL 12 o PARIDERA 3",
                textoAceptar: "Restaurar aquí"
            });
            if (otra) await restaurarCerda(serial, otra);
            return;
        }
        notificar(`No se pudo restaurar: ${mensaje}`);
        return;
    }
    notificar(`✅ Cerda ${serial} restaurada.`);
    await cargarPapelera();
    await cargarCerdas();
}

async function eliminarCerdaDefinitivo(serial) {
    // Un solo cuadro: el botón "Borrar" solo se activa al escribir el serial exacto.
    const confirmacion = await pedirTexto({
        titulo: "Borrar definitivamente",
        mensaje: `Vas a borrar la cerda ${serial} con todas sus inseminaciones, partos y lechones.\nEsto NO se puede deshacer.\n\nPara confirmar, escribe el serial: ${serial}`,
        placeholder: serial,
        textoAceptar: "Borrar para siempre",
        peligro: true,
        exigirTexto: serial
    });
    if (!confirmacion) return;
    const res = await fetch(`${API_URL}/cerdas/${encodeURIComponent(serial)}/definitivo`, { method: "DELETE" });
    if (!res.ok) {
        notificar(`No se pudo borrar: ${await extraerMensajeError(res)}`);
        return;
    }
    await cargarLotesSilencioso();
    await cargarPapelera();
}

async function ejecutarAccionDirectaCerda(serial, accion) {
    const res = await fetch(`${API_URL}/cerdas/${encodeURIComponent(serial)}/${accion}`, { method: "PUT" });
    if (!res.ok) {
        notificar(`Error: ${await extraerMensajeError(res)}`);
        return;
    }
    mostrarTodasLasCerdasEnFiltro();
    await cargarCerdas();
}

function abrirModalProducto(serial, accion) {
    document.getElementById("prod-serial").value = serial;
    document.getElementById("prod-accion").value = accion;
    document.getElementById("prod-fecha").valueAsDate = new Date();

    const esIniciar = accion === "iniciar-producto";
    document.getElementById("prod-modal-titulo").textContent = esIniciar
        ? "💊 Aplicar Producto Oral"
        : "🛑 Dejar Producto (Entrar en Calor)";
    document.getElementById("prod-fecha-label").textContent = esIniciar
        ? "Fecha en que se empieza a aplicar el producto:"
        : "Fecha en que se deja de aplicar el producto:";

    document.getElementById("modal-producto").classList.remove("hidden");
}

document.getElementById("form-producto").addEventListener("submit", async (e) => {
    e.preventDefault();
    const serial = document.getElementById("prod-serial").value;
    const accion = document.getElementById("prod-accion").value;
    const fecha = document.getElementById("prod-fecha").value;

    const res = await fetch(`${API_URL}/cerdas/${encodeURIComponent(serial)}/${accion}?fecha=${encodeURIComponent(fecha)}`, {
        method: "PUT"
    });
    if (!res.ok) {
        notificar(`Error: ${await extraerMensajeError(res)}`);
        return;
    }
    cerrarModal("modal-producto");
    mostrarTodasLasCerdasEnFiltro();
    await cargarCerdas();
});

let numeroReceloActual = 1;

function abrirModalRecelo(serial, numeroRecelo) {
    numeroReceloActual = numeroRecelo;
    document.getElementById("recelo-titulo").textContent = `Validar Recelo ${numeroRecelo} (${numeroRecelo === 1 ? "Día 19" : "Día 39"})`;
    document.getElementById("recelo-serial").value = serial;
    document.getElementById("recelo-resultado").value = "SI";
    toggleSelectorNuevaBandaRecelo();
    document.getElementById("modal-recelo").classList.remove("hidden");
}

function toggleSelectorNuevaBandaRecelo() {
    const res = document.getElementById("recelo-resultado").value;
    document.getElementById("recelo-cambio-banda-box").classList.toggle("hidden", res === "SI");
}

document.getElementById("form-recelo").addEventListener("submit", async (e) => {
    e.preventDefault();
    const serial = document.getElementById("recelo-serial").value;
    const quedoPrenada = document.getElementById("recelo-resultado").value === "SI";
    const nuevaBandaId = document.getElementById("recelo-nueva-banda").value;

    if (!quedoPrenada && !nuevaBandaId) {
        notificar("⚠️ Seleccione la nueva Banda a la que pasará la cerda vacía.");
        return;
    }

    // Aviso si todavía no han pasado los días del recelo (19 o 39 desde la inseminación).
    const cerda = cerdasGlobales.find(c => c.serial === serial);
    const diasRequeridos = numeroReceloActual === 1 ? 19 : 39;
    if (cerda && cerda.fechaUltimaInseminacion) {
        const diasPasados = calcularDiasTranscurridos(cerda.fechaUltimaInseminacion);
        if (diasPasados < diasRequeridos) {
            const seguir = await confirmar({
                titulo: `El recelo ${numeroReceloActual} aún no llega`,
                mensaje: `Lleva ${diasPasados} día(s) desde la inseminación y el recelo es al día ${diasRequeridos}.\n\n¿Seguro que deseas registrarlo ya?`,
                textoAceptar: "Sí, continuar",
                textoCancelar: "Esperar"
            });
            if (!seguir) return;
        }
    }

    let url = `${API_URL}/cerdas/${encodeURIComponent(serial)}/recelo?quedoPrenada=${quedoPrenada}`;
    if (!quedoPrenada && nuevaBandaId) {
        url += `&nuevaBandaId=${encodeURIComponent(nuevaBandaId)}`;
    }

    const res = await fetch(url, { method: "PUT" });
    if (!res.ok) {
        notificar(`Error: ${await extraerMensajeError(res)}`);
        return;
    }
    cerrarModal("modal-recelo");
    mostrarTodasLasCerdasEnFiltro();
    await cargarCerdas();
});

function abrirModalInseminacion(serial) {
    document.getElementById("ins-serial").value = serial;
    document.getElementById("ins-fecha").valueAsDate = new Date();
    mostrarEstimadoParto("ins-fecha", "ins-estimado-parto");
    document.getElementById("modal-inseminacion").classList.remove("hidden");
}

document.getElementById("form-inseminacion").addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = {
        serialCerda: document.getElementById("ins-serial").value,
        fechaInseminacion: document.getElementById("ins-fecha").value,
        horario: document.getElementById("ins-horario").value,
        encargado: document.getElementById("ins-encargado").value.trim(),
        tipoSemen: document.getElementById("ins-semen").value,
        costoInseminacion: document.getElementById("ins-costo").value === "" ? null : Number(document.getElementById("ins-costo").value)
    };
    const res = await fetch(`${API_URL}/inseminaciones`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        notificar(`Error: ${await extraerMensajeError(res)}`);
        return;
    }
    cerrarModal("modal-inseminacion");
    e.target.reset();
    mostrarTodasLasCerdasEnFiltro();
    await cargarCerdas();
});

function abrirModalTraslado(serial) {
    actualizarDatalistsGlobales();
    document.getElementById("traslado-serial").value = serial;
    document.getElementById("traslado-paridera").value = "";
    document.getElementById("modal-traslado").classList.remove("hidden");
}

document.getElementById("form-traslado").addEventListener("submit", async (e) => {
    e.preventDefault();
    const serial = document.getElementById("traslado-serial").value;
    const parideraValidada = normalizarYValidarParidera(document.getElementById("traslado-paridera").value);
    if (!parideraValidada) return;

    const res = await fetch(`${API_URL}/cerdas/${encodeURIComponent(serial)}/trasladar?nuevaUbicacion=${encodeURIComponent(parideraValidada)}`, {
        method: "PUT"
    });
    if (!res.ok) {
        notificar(`Error: ${await extraerMensajeError(res)}`);
        return;
    }
    cerrarModal("modal-traslado");
    mostrarTodasLasCerdasEnFiltro();
    await cargarCerdas();
});

// ==========================================
// REGISTRO DE PARTO DINÁMICO POR CADA HIJO (EN GRAMOS)
// ==========================================
function generarFormulariosCrias(inputTotalId, containerId) {
    const cantidad = Number(document.getElementById(inputTotalId).value);
    const contenedor = document.getElementById(containerId);
    contenedor.innerHTML = "";

    if (!cantidad || cantidad < 1 || cantidad > 30) return;

    for (let i = 1; i <= cantidad; i++) {
        contenedor.innerHTML += `
            <div class="fila-cria-parto" style="border:1px solid var(--border); background:#f9fafb; padding:0.6rem; border-radius:8px; display:flex; flex-direction:column; gap:0.4rem;">
                <strong style="font-size:0.85rem; color:#1e6f50;">🐽 Hijo #${i}</strong>
                <div style="display:grid; grid-template-columns: 1fr 1.3fr 1fr; gap:0.4rem;">
                    <select class="cria-sexo" required>
                        <option value="MACHO">MACHO</option>
                        <option value="HEMBRA">HEMBRA</option>
                    </select>
                    <select class="cria-estado" required>
                        <option value="VIVO">✅ Nacido Vivo</option>
                        <option value="NACIDO_MUERTO">❌ Nacido Muerto</option>
                        <option value="SACRIFICADO">⚠️ Sacrificado</option>
                        <option value="MOMIA">🦴 Momia</option>
                    </select>
                    <input type="number" step="1" min="50" class="cria-peso" placeholder="Peso (g)" value="700" required>
                </div>
            </div>`;
    }
}

function recolectarCriasDesdeContenedor(containerId) {
    const contenedor = document.getElementById(containerId);
    const filas = contenedor.querySelectorAll(".fila-cria-parto");
    if (filas.length === 0) return null;

    const crias = [];
    let vivos = 0, muertos = 0, sacrificados = 0, momias = 0;
    let sumaPesos = 0, conteoPesos = 0;

    filas.forEach(fila => {
        const genero = fila.querySelector(".cria-sexo").value;
        const estadoNacimiento = fila.querySelector(".cria-estado").value;
        const peso = Number(fila.querySelector(".cria-peso").value) || 0;

        if (estadoNacimiento === "VIVO") vivos++;
        else if (estadoNacimiento === "NACIDO_MUERTO") muertos++;
        else if (estadoNacimiento === "SACRIFICADO") sacrificados++;
        else if (estadoNacimiento === "MOMIA") momias++;

        if (peso > 0) {
            sumaPesos += peso;
            conteoPesos++;
        }

        crias.push({ genero, estadoNacimiento, peso });
    });

    const pesoPromedioNacimiento = conteoPesos > 0 ? Math.round(sumaPesos / conteoPesos) : 0;
    return { crias, vivos, muertos, sacrificados, momias, pesoPromedioNacimiento };
}

function abrirModalParto(serial, bandaId) {
    document.getElementById("parto-serial").value = serial;
    document.getElementById("parto-bandaId").value = bandaId;
    document.getElementById("parto-fecha").valueAsDate = new Date();
    document.getElementById("parto-total-hijos").value = "";
    document.getElementById("parto-crias-container").innerHTML = "";
    document.getElementById("modal-parto").classList.remove("hidden");
}

document.getElementById("form-parto").addEventListener("submit", async (e) => {
    e.preventDefault();
    const datosCrias = recolectarCriasDesdeContenedor("parto-crias-container");
    if (!datosCrias) {
        notificar("⚠️ Ingresa la cantidad total de hijos para llenar el formulario de cada cría.");
        return;
    }

    const payload = {
        serialCerda: document.getElementById("parto-serial").value,
        bandaId: Number(document.getElementById("parto-bandaId").value),
        fechaPartoReal: document.getElementById("parto-fecha").value,
        nacidosVivos: datosCrias.vivos,
        nacidosMuertos: datosCrias.muertos,
        sacrificados: datosCrias.sacrificados,
        momias: datosCrias.momias,
        pesoPromedioNacimiento: datosCrias.pesoPromedioNacimiento,
        observaciones: document.getElementById("parto-obs").value.trim(),
        crias: datosCrias.crias
    };

    const res = await fetch(`${API_URL}/partos`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        notificar(`Error registrando parto: ${await extraerMensajeError(res)}`);
        return;
    }
    cerrarModal("modal-parto");
    e.target.reset();
    document.getElementById("parto-crias-container").innerHTML = "";
    mostrarTodasLasCerdasEnFiltro();
    await cargarLotesSilencioso();
    await cargarCerdas();
});

function abrirModalDestete(serial) {
    actualizarDatalistsGlobales();
    document.getElementById("destete-serial").value = serial;
    document.getElementById("destete-corral").value = "";
    document.getElementById("modal-destete").classList.remove("hidden");
}

document.getElementById("form-destete").addEventListener("submit", async (e) => {
    e.preventDefault();
    const serial = document.getElementById("destete-serial").value;
    const corralValidado = normalizarYValidarCorral(document.getElementById("destete-corral").value, false);
    if (!corralValidado) return;

    const res = await fetch(`${API_URL}/cerdas/${encodeURIComponent(serial)}/destetar?nuevoCorral=${encodeURIComponent(corralValidado)}`, {
        method: "PUT"
    });
    if (!res.ok) {
        notificar(`Error: ${await extraerMensajeError(res)}`);
        return;
    }
    cerrarModal("modal-destete");
    mostrarTodasLasCerdasEnFiltro();
    await cargarCerdas();
});

// ==========================================
// 5. LOTES AUTOMÁTICOS DE LECHONES, CUIDO Y BAJAS
// ==========================================
async function cargarLotesSilencioso() {
    try {
        const res = await fetch(`${API_URL}/lotes`);
        if (res.ok) lotesGlobales = await res.json();
    } catch (e) { /* Silencioso */ }
}

async function cargarLotes() {
    try {
        const res = await fetch(`${API_URL}/lotes`);
        if (!res.ok) return;
        lotesGlobales = await res.json();
        actualizarDatalistsGlobales();

        const contenedor = document.getElementById("lista-lotes");
        contenedor.innerHTML = "";

        if (lotesGlobales.length === 0) {
            contenedor.innerHTML = "<p>Aún no hay lotes creados. Se generarán automáticamente (Lote 1, Lote 2...) cuando las cerdas de una banda comiencen a parir.</p>";
            return;
        }

        lotesGlobales.forEach(l => {
            const costoTotal = l.costoTotalLote ?? 0;
            const costoUnit = l.costoPorCerdo ?? 0;
            const estadoLote = l.estado || "ABIERTO";
            const badgeColor = estadoLote === "CERRADO"
                ? "background:#dcfce7; color:#166534;"
                : "background:#fef3c7; color:#92400e;";

            contenedor.innerHTML += `
                <div class="card">
                    <div class="card-header-flex">
                        <h3>${l.serialLote}</h3>
                        <span class="badge" style="${badgeColor}">${estadoLote === "CERRADO" ? "🔒 CERRADO (Completo)" : "🟢 ABIERTO (Recibiendo partos)"}</span>
                    </div>
                    <p><strong>Banda Origen:</strong> ${l.nombreBanda}</p>
                    <p><strong>Ubicación:</strong> ${l.corralUbicacion}</p>
                    <p><strong>Lechones Vivos:</strong> ${l.cantidadCerdosActual}</p>
                    <p><strong>Total Gasto Lote:</strong> $${costoTotal}</p>
                    <p><strong>Costo por Cerdo:</strong> $${costoUnit}</p>
                    <div style="background:#f9fafb; border:1px solid var(--border); border-radius:6px; padding:0.5rem; margin-top:0.6rem; font-size:0.78rem; color:#374151;">
                        <strong>📅 Cronograma Post-Parto (${l.nombreBanda}):</strong><br>
                        · Día 1: DHA · Día 7: Concentrado F1<br>
                        · Día 12: Vacuna Parvo · Día 19: Vacunas + Chapetas<br>
                        · Día 21: Destete con Antibiótico
                    </div>
                    <button class="btn-primary" style="width:100%; margin-top:0.5rem;" onclick="abrirModalCuidoLote('${l.serialLote}', ${l.bandaId}, '${l.nombreBanda}')">
                        🌾 Aplicar Cuido / Proceso al Lote
                    </button>
                    <button class="btn-danger" onclick="abrirModalBajaLechon(${l.id}, '${l.serialLote}', ${l.bandaId})">
                        ➖ Registrar Baja / Eliminar 1 Cerdo
                    </button>
                    <button class="btn-outline-stats" onclick="irAEstadisticasLote(${l.id})">
                        📊 Ver Estadísticas de este Lote
                    </button>
                </div>`;
        });
    } catch (error) {
        console.error("Error cargando lotes:", error);
    }
}

async function abrirModalCuidoLote(serialLote, bandaId, nombreBanda) {
    const res = await fetch(`${API_URL}/inventario`);
    if (res.ok) {
        const productos = await res.json();
        const select = document.getElementById("cuido-inventarioId");
        select.innerHTML = '<option value="">Seleccione Producto...</option>' +
            productos.map(p => `<option value="${p.id}">${p.nombreProducto} (Stock: ${p.cantidadDisponible} ${p.unidadMedida})</option>`).join("");
    }
    document.getElementById("cuido-lote-info").value = `${serialLote} · ${nombreBanda}`;
    document.getElementById("cuido-bandaId").value = bandaId;
    document.getElementById("modal-cuido-lote").classList.remove("hidden");
}

document.getElementById("form-cuido-lote").addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = {
        bandaId: Number(document.getElementById("cuido-bandaId").value),
        inventarioId: Number(document.getElementById("cuido-inventarioId").value),
        cantidadUsada: Number(document.getElementById("cuido-cantidad").value),
        descripcionProceso: document.getElementById("cuido-proceso").value
    };
    const res = await fetch(`${API_URL}/inventario/consumir`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        notificar(`Error aplicando cuido/proceso: ${await extraerMensajeError(res)}`);
        return;
    }
    cerrarModal("modal-cuido-lote");
    e.target.reset();
    await cargarLotes();
    notificar("✅ Cuido / proceso aplicado al lote y sumado a su costo.");
});

function abrirModalBajaLechon(loteId, serialLote, bandaId) {
    const madresBanda = cerdasGlobales.filter(c => c.bandaId === bandaId);
    const listaMadres = madresBanda.length > 0 ? madresBanda : cerdasGlobales;

    if (listaMadres.length === 0) {
        notificar("⚠️ No hay madres registradas para asociar la baja.");
        return;
    }

    document.getElementById("baja-lote-id").value = loteId;
    document.getElementById("baja-lote-info").value = `${serialLote}`;
    document.getElementById("baja-madre-serial").innerHTML = listaMadres
        .map(m => `<option value="${m.serial}">${m.serial} (${m.ubicacion})</option>`)
        .join("");
    document.getElementById("baja-culpa-madre").value = "true";
    document.getElementById("modal-baja-lechon").classList.remove("hidden");
}

document.getElementById("form-baja-lechon").addEventListener("submit", async (e) => {
    e.preventDefault();
    const loteId = document.getElementById("baja-lote-id").value;
    const payload = {
        serialMadre: document.getElementById("baja-madre-serial").value,
        culpaMadre: document.getElementById("baja-culpa-madre").value === "true"
    };

    const res = await fetch(`${API_URL}/lotes/${loteId}/baja-cerdo`, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        notificar(`Error registrando baja: ${await extraerMensajeError(res)}`);
        return;
    }
    cerrarModal("modal-baja-lechon");
    await cargarLotes();
    await cargarCerdas();
});

// ==========================================
// 6. ESTADÍSTICAS (POR BANDAS, POR LOTES Y POR CERDA - SIN REPETIR GRÁFICAS)
// ==========================================
function cambiarModoEstadistica(modo) {
    document.getElementById("tab-est-bandas").className = modo === "BANDAS" ? "btn-primary" : "btn-secondary";
    document.getElementById("tab-est-lotes").className = modo === "LOTES" ? "btn-primary" : "btn-secondary";
    document.getElementById("tab-est-cerdas").className = modo === "CERDAS" ? "btn-primary" : "btn-secondary";

    document.getElementById("selector-est-bandas").classList.toggle("hidden", modo !== "BANDAS");
    document.getElementById("selector-est-lotes").classList.toggle("hidden", modo !== "LOTES");
    document.getElementById("selector-est-cerdas").classList.toggle("hidden", modo !== "CERDAS");

    actualizarSelectoresEstadisticas();

    if (modo === "BANDAS") cargarEstadisticasPorBanda();
    if (modo === "LOTES") {
        const sel = document.getElementById("est-select-lote");
        if (!sel.value && lotesGlobales.length > 0) sel.value = lotesGlobales[0].id;
        if (sel.value) cargarEstadisticasPorLote();
        else {
            destruirGraficasPrevias();
            document.getElementById("resultado-estadisticas").innerHTML = `<div class="card"><p>Aún no hay lotes creados por las bandas.</p></div>`;
        }
    }
    if (modo === "CERDAS") {
        const sel = document.getElementById("est-select-cerda");
        if (!sel.value && cerdasGlobales.length > 0) sel.value = cerdasGlobales[0].serial;
        if (sel.value) cargarEstadisticasPorCerda();
    }
}

function buscarCerdaEstadisticasPorTexto(texto) {
    const clave = normalizarClaveBusqueda(texto);
    if (!clave) return;

    const encontrada = cerdasGlobales.find(c => normalizarClaveBusqueda(c.serial) === clave)
        || cerdasGlobales.find(c => normalizarClaveBusqueda(c.serial).includes(clave));

    if (encontrada) {
        document.getElementById("est-select-cerda").value = encontrada.serial;
        cargarEstadisticasPorCerda();
    }
}

// Cada consulta de estadísticas recibe un número. Si llega una respuesta vieja (de una consulta
// anterior que tardó más), se descarta. Antes, "Ver estadísticas" de una cerda terminaba mostrando
// la vista general porque esa respuesta llegaba después y sobrescribía la de la cerda.
let ultimaConsultaEstadisticas = 0;

function destruirGraficasPrevias() {
    if (chartInstancia1) { chartInstancia1.destroy(); chartInstancia1 = null; }
    if (chartInstancia2) { chartInstancia2.destroy(); chartInstancia2 = null; }
}

async function cargarEstadisticasPorBanda() {
    const miConsulta = ++ultimaConsultaEstadisticas;
    const valBanda = document.getElementById("est-select-banda").value;
    if (!valBanda || valBanda === "TODAS") {
        const res = await fetch(`${API_URL}/estadisticas/general`);
        if (!res.ok) return;
        const est = await res.json();
        if (miConsulta !== ultimaConsultaEstadisticas) return;
        destruirGraficasPrevias();

        document.getElementById("resultado-estadisticas").innerHTML = `
            <div class="kpi-grid">
                <div class="kpi-card"><span>Total Cerdas</span><strong>${est.totalCerdas}</strong></div>
                <div class="kpi-card"><span>Bandas Activas</span><strong>${est.totalBandas}</strong></div>
                <div class="kpi-card"><span>Lotes Generados</span><strong>${est.totalLotesActivos}</strong></div>
                <div class="kpi-card"><span>Lechones en Lotes</span><strong>${est.totalLechonesVivosEnLotes}</strong></div>
                <div class="kpi-card"><span>Nacidos Vivos</span><strong>${est.totalNacidosVivosHistoricos}</strong></div>
                <div class="kpi-card"><span>Inversión Total</span><strong>$${est.inversionTotalLotes}</strong></div>
            </div>
            <div class="charts-grid">
                <div class="chart-box"><h4>📊 Nacidos Vivos vs. Bajas por Banda (Barras)</h4><canvas id="chart-gen-bandas"></canvas></div>
                <div class="chart-box"><h4>🍩 Distribución de Inversión ($) por Banda (Dona)</h4><canvas id="chart-gen-costos"></canvas></div>
            </div>
        `;
        if (typeof Chart !== "undefined" && est.resumenPorBandas.length > 0) {
            chartInstancia1 = new Chart(document.getElementById("chart-gen-bandas"), {
                type: "bar",
                data: {
                    labels: est.resumenPorBandas.map(b => b.nombreBanda),
                    datasets: [
                        { label: "Nacidos Vivos", data: est.resumenPorBandas.map(b => b.totalNacidosVivosBanda), backgroundColor: "#16a34a" },
                        { label: "Bajas", data: est.resumenPorBandas.map(b => b.totalBajasBanda), backgroundColor: "#dc2626" }
                    ]
                },
                options: { responsive: true }
            });
            chartInstancia2 = new Chart(document.getElementById("chart-gen-costos"), {
                type: "doughnut",
                data: {
                    labels: est.resumenPorBandas.map(b => b.nombreBanda),
                    datasets: [{
                        label: "Gasto Total ($)",
                        data: est.resumenPorBandas.map(b => b.gastoTotalBanda),
                        backgroundColor: ["#2563eb", "#16a34a", "#f59e0b", "#7c3aed", "#dc2626", "#0891b2"]
                    }]
                },
                options: { responsive: true }
            });
        }
        return;
    }

    const res = await fetch(`${API_URL}/estadisticas/banda/${valBanda}`);
    if (!res.ok) return;
    const est = await res.json();
    if (miConsulta !== ultimaConsultaEstadisticas) return;
    destruirGraficasPrevias();

    document.getElementById("resultado-estadisticas").innerHTML = `
        <div class="kpi-grid">
            <div class="kpi-card"><span>Cerdas en ${est.nombreBanda}</span><strong>${est.totalCerdasEnBanda}</strong></div>
            <div class="kpi-card"><span>Lotes de la Banda</span><strong>${est.totalLotesEnBanda}</strong></div>
            <div class="kpi-card"><span>Lechones Activos</span><strong>${est.totalCerdosActivosEnLotes}</strong></div>
            <div class="kpi-card"><span>Nacidos Vivos</span><strong>${est.totalNacidosVivosBanda}</strong></div>
            <div class="kpi-card"><span>Gasto Total Banda</span><strong>$${est.gastoTotalBanda}</strong></div>
            <div class="kpi-card"><span>Costo / Cerdo</span><strong>$${est.costoPromedioPorCerdo}</strong></div>
        </div>
        <div class="table-wrapper">
            <h3>🐖 Cerdas pertenecientes a ${est.nombreBanda}</h3>
            <table class="erp-table">
                <thead><tr><th>Serial</th><th>Estado</th><th>Ubicación</th><th>Partos</th><th>Nacidos Vivos</th><th>Bajas</th></tr></thead>
                <tbody>
                    ${est.cerdas.map(c => `<tr><td><strong>${c.serial}</strong></td><td>${c.estado}</td><td>${c.ubicacion}</td><td>${c.partosEnBanda}</td><td>${c.nacidosVivos}</td><td>${c.totalBajas}</td></tr>`).join("")}
                </tbody>
            </table>
        </div>
    `;
}

async function cargarEstadisticasPorLote() {
    const miConsulta = ++ultimaConsultaEstadisticas;
    const loteId = Number(document.getElementById("est-select-lote").value);
    if (!loteId) return;

    const lote = lotesGlobales.find(l => l.id === loteId);
    if (!lote) return;

    const res = await fetch(`${API_URL}/estadisticas/banda/${lote.bandaId}`);
    if (!res.ok) return;
    const est = await res.json();
    if (miConsulta !== ultimaConsultaEstadisticas) return;
    destruirGraficasPrevias();

    document.getElementById("resultado-estadisticas").innerHTML = `
        <div class="card" style="margin-bottom:1.5rem;">
            <h2>🐽 ${lote.serialLote} · ${lote.nombreBanda} (${lote.estado || "ABIERTO"})</h2>
            <p><strong>Ubicación:</strong> ${lote.corralUbicacion}</p>
        </div>
        <div class="kpi-grid">
            <div class="kpi-card"><span>Lechones Vivos</span><strong>${lote.cantidadCerdosActual}</strong></div>
            <div class="kpi-card"><span>Gasto Total del Lote</span><strong>$${lote.costoTotalLote}</strong></div>
            <div class="kpi-card"><span>Costo Unitario / Cerdo</span><strong>$${lote.costoPorCerdo}</strong></div>
            <div class="kpi-card"><span>Nacidos Vivos (${est.nombreBanda})</span><strong>${est.totalNacidosVivosBanda}</strong></div>
        </div>
        <div class="charts-grid">
            <div class="chart-box"><h4>🥧 Supervivencia vs. Bajas del Lote (Pastel)</h4><canvas id="chart-lote-pastel"></canvas></div>
            <div class="chart-box"><h4>📊 Rendimiento por Madre de ${est.nombreBanda} (Barras)</h4><canvas id="chart-lote-madres"></canvas></div>
        </div>
    `;

    if (typeof Chart !== "undefined") {
        chartInstancia1 = new Chart(document.getElementById("chart-lote-pastel"), {
            type: "pie",
            data: {
                labels: ["Lechones Activos", "Bajas Históricas Banda"],
                datasets: [{
                    data: [lote.cantidadCerdosActual, est.totalBajasBanda],
                    backgroundColor: ["#16a34a", "#dc2626"]
                }]
            },
            options: { responsive: true }
        });
        if (est.cerdas.length > 0) {
            chartInstancia2 = new Chart(document.getElementById("chart-lote-madres"), {
                type: "bar",
                data: {
                    labels: est.cerdas.map(c => c.serial),
                    datasets: [
                        { label: "Nacidos Vivos", data: est.cerdas.map(c => c.nacidosVivos), backgroundColor: "#16a34a" },
                        { label: "Bajas", data: est.cerdas.map(c => c.totalBajas), backgroundColor: "#dc2626" }
                    ]
                },
                options: { responsive: true }
            });
        }
    }
}

async function cargarEstadisticasPorCerda() {
    const miConsulta = ++ultimaConsultaEstadisticas;
    const serial = document.getElementById("est-select-cerda").value;
    if (!serial) return;

    const res = await fetch(`${API_URL}/estadisticas/cerda/${encodeURIComponent(serial)}`);
    if (!res.ok) return;
    const est = await res.json();
    if (miConsulta !== ultimaConsultaEstadisticas) return;
    destruirGraficasPrevias();

    document.getElementById("resultado-estadisticas").innerHTML = `
        <div class="card" style="margin-bottom:1.5rem;">
            <h2>🐖 Hoja Individual: ${est.serial}</h2>
            <p><strong>Banda:</strong> ${est.nombreBanda} · <strong>Ubicación:</strong> ${est.ubicacion} · <strong>Estado:</strong> ${est.estado}</p>
            <p><strong>Calidad Maternal:</strong> <span class="badge">${est.calidad}</span> ${est.motivoBajaCalidad ? `(${est.motivoBajaCalidad})` : ""}</p>
        </div>

        <h3 style="margin-bottom:0.6rem;">🔢 Cantidades Históricas</h3>
        <div class="kpi-grid">
            <div class="kpi-card"><span>Inseminaciones</span><strong>${est.totalInseminaciones}</strong></div>
            <div class="kpi-card"><span>Ins. Exitosas / Fallidas</span><strong>${est.inseminacionesExitosas} / ${est.inseminacionesFallidas}</strong></div>
            <div class="kpi-card"><span>Partos Totales</span><strong>${est.totalPartos}</strong></div>
            <div class="kpi-card"><span>Total Crías Nacidas</span><strong>${est.totalCriasNacidas}</strong></div>
            <div class="kpi-card"><span>Nacidos Vivos</span><strong>${est.totalNacidosVivos}</strong></div>
            <div class="kpi-card"><span>Bajas (M / S / Mom)</span><strong>${est.totalBajas} (${est.totalNacidosMuertos}/${est.totalSacrificados}/${est.totalMomias})</strong></div>
        </div>

        <h3 style="margin:1rem 0 0.6rem;">📈 Porcentajes y Promedios</h3>
        <div class="kpi-grid">
            <div class="kpi-card"><span>Efectividad Inseminación</span><strong>${est.porcentajeEfectividadInseminacion}%</strong></div>
            <div class="kpi-card"><span>Tasa Supervivencia</span><strong>${est.porcentajeSupervivencia}%</strong></div>
            <div class="kpi-card"><span>Tasa Mortalidad</span><strong>${est.porcentajeMortalidad}%</strong></div>
            <div class="kpi-card"><span>Prom. Camada Total</span><strong>${est.promedioTotalNacidosPorParto}</strong></div>
            <div class="kpi-card"><span>Prom. Vivos / Parto</span><strong>${est.promedioVivosPorParto}</strong></div>
            <div class="kpi-card"><span>Prom. Bajas / Parto</span><strong>${est.promedioBajasPorParto}</strong></div>
            <div class="kpi-card"><span>Peso Prom. Nacer</span><strong>${est.pesoPromedioGeneral} g</strong></div>
            <div class="kpi-card"><span>Hijos que mató la madre</span><strong>${est.lechonesMuertosPorMadre} (prom. ${est.promedioMuertosPorMadrePorParto} / parto)</strong></div>
        </div>

        <div class="charts-grid" style="margin-top:1.5rem;">
            <div class="chart-box">
                <h4>📊 Rendimiento por Parto (Barras)</h4>
                ${est.historialPartos.length === 0
                    ? `<p style="color:#64748b;">Sin partos registrados para graficar.</p>`
                    : `<canvas id="chart-cerda-barras"></canvas>`}
            </div>
            <div class="chart-box">
                <h4>🥧 Distribución Total de Crías (Pastel)</h4>
                ${est.totalCriasNacidas === 0
                    ? `<p style="color:#64748b;">Sin crías registradas para distribuir.</p>`
                    : `<canvas id="chart-cerda-pastel"></canvas>`}
            </div>
        </div>

        <div class="table-wrapper" style="max-height: 340px; overflow-y: auto;">
            <h3>💉 Historial de Inseminaciones</h3>
            <table class="erp-table">
                <thead><tr><th>Fecha</th><th>Jornada</th><th>Responsable</th><th>Semen</th><th>Costo</th><th>Parto Estimado (Día y Fecha)</th><th>Resultado</th></tr></thead>
                <tbody>
                    ${est.historialInseminaciones.length === 0
                        ? `<tr><td colspan="7">Sin inseminaciones registradas.</td></tr>`
                        : est.historialInseminaciones.map(i => `
                            <tr>
                                <td>${i.fechaInseminacion}</td>
                                <td>${i.horario}</td>
                                <td>${esc(i.encargado)}</td>
                                <td>${esc(i.tipoSemen)}</td>
                                <td>${i.costoInseminacion != null ? formatearDinero(i.costoInseminacion) : "-"}</td>
                                <td><strong>${formatearFechaConDiaSemana(i.fechaPartoEstimado)}</strong></td>
                                <td>${i.estadoResultado}</td>
                            </tr>`).join("")}
                </tbody>
            </table>
        </div>

        <div class="table-wrapper" style="max-height: 340px; overflow-y: auto;">
            <h3>🐽 Historial de Partos</h3>
            <table class="erp-table">
                <thead><tr><th>Fecha Parto</th><th>Vivos</th><th>Muertos</th><th>Sacrificados</th><th>Momias</th><th>Peso Prom.</th><th>Obs.</th></tr></thead>
                <tbody>
                    ${est.historialPartos.length === 0
                        ? `<tr><td colspan="7">Sin partos registrados.</td></tr>`
                        : est.historialPartos.map(p => `
                            <tr>
                                <td>${p.fechaPartoReal}</td>
                                <td><strong>${p.nacidosVivos}</strong></td>
                                <td>${p.nacidosMuertos}</td>
                                <td>${p.sacrificados}</td>
                                <td>${p.momias}</td>
                                <td>${p.pesoPromedioNacimiento} g</td>
                                <td>${esc(p.observaciones)}</td>
                            </tr>`).join("")}
                </tbody>
            </table>
        </div>
    `;

    if (typeof Chart !== "undefined") {
        if (est.historialPartos.length > 0) {
            const partosCronologicos = [...est.historialPartos].reverse();
            chartInstancia1 = new Chart(document.getElementById("chart-cerda-barras"), {
                type: "bar",
                data: {
                    labels: partosCronologicos.map((p, idx) => `Parto ${idx + 1} (${p.fechaPartoReal})`),
                    datasets: [
                        {
                            label: "Nacidos Vivos",
                            data: partosCronologicos.map(p => p.nacidosVivos),
                            backgroundColor: "#16a34a"
                        },
                        {
                            label: "Bajas (M + S + Mom)",
                            data: partosCronologicos.map(p => p.nacidosMuertos + p.sacrificados + p.momias),
                            backgroundColor: "#dc2626"
                        }
                    ]
                },
                options: { responsive: true }
            });
        }

        if (est.totalCriasNacidas > 0) {
            chartInstancia2 = new Chart(document.getElementById("chart-cerda-pastel"), {
                type: "pie",
                data: {
                    labels: ["Nacidos Vivos", "Nacidos Muertos", "Sacrificados", "Momias"],
                    datasets: [{
                        data: [
                            est.totalNacidosVivos,
                            est.totalNacidosMuertos,
                            est.totalSacrificados,
                            est.totalMomias
                        ],
                        backgroundColor: ["#16a34a", "#dc2626", "#f59e0b", "#64748b"]
                    }]
                },
                options: {
                    responsive: true,
                    plugins: {
                        tooltip: {
                            callbacks: {
                                label: (ctx) => {
                                    const valor = ctx.raw || 0;
                                    const pct = ((valor * 100) / est.totalCriasNacidas).toFixed(1);
                                    return `${ctx.label}: ${valor} (${pct}%)`;
                                }
                            }
                        }
                    }
                }
            });
        }
    }
}

// ==========================================
// 7. CALENDARIO MENSUAL (BANDAS, LOTES Y CERDAS)
// ==========================================
async function cargarEventosCalendario() {
    const res = await fetch(`${API_URL}/calendario`);
    if (!res.ok) return;
    eventosCalendarioGlobales = await res.json();
    renderizarCalendarioMensual();
}

function actualizarSelectorCalendario() {
    const tipo = document.getElementById("cal-tipo-filtro").value;
    const selectValor = document.getElementById("cal-valor-filtro");
    const selectCerda = document.getElementById("cal-cerda-select");

    selectValor.classList.add("hidden");
    selectCerda.classList.add("hidden");

    if (tipo === "BANDA") {
        selectValor.classList.remove("hidden");
        selectValor.innerHTML = bandasGlobales.map(b => `<option value="${b.id}">${b.nombreBanda}</option>`).join("");
    } else if (tipo === "LOTE") {
        selectValor.classList.remove("hidden");
        selectValor.innerHTML = lotesGlobales.length === 0
            ? '<option value="">Sin lotes generados</option>'
            : lotesGlobales.map(l => `<option value="${l.bandaId}">${l.serialLote} (${l.nombreBanda})</option>`).join("");
    } else if (tipo === "CERDA") {
        selectCerda.classList.remove("hidden");
        selectCerda.innerHTML = '<option value="TODAS">Todas las Cerdas</option>' +
            cerdasGlobales.map(c => `<option value="${c.serial}">${c.serial} · ${c.nombreBanda} (${c.ubicacion})</option>`).join("");
    }
    renderizarCalendarioMensual();
}

function cambiarMes(delta) {
    fechaCalendarioActual.setMonth(fechaCalendarioActual.getMonth() + delta);
    renderizarCalendarioMensual();
}

function renderizarCalendarioMensual() {
    const anio = fechaCalendarioActual.getFullYear();
    const mes = fechaCalendarioActual.getMonth();
    const nombresMeses = ["ENERO", "FEBRERO", "MARZO", "ABRIL", "MAYO", "JUNIO", "JULIO", "AGOSTO", "SEPTIEMBRE", "OCTUBRE", "NOVIEMBRE", "DICIEMBRE"];
    document.getElementById("cal-mes-anio").textContent = `${nombresMeses[mes]} ${anio}`;

    const tipoFiltro = document.getElementById("cal-tipo-filtro").value;
    const valorBanda = document.getElementById("cal-valor-filtro").value;
    const serialCerdaSel = document.getElementById("cal-cerda-select").value;

    const eventosFiltrados = eventosCalendarioGlobales.filter(ev => {
        if (tipoFiltro === "BANDA") {
            return ev.bandaId === Number(valorBanda) && ev.serialCerda === "PROMEDIO_BANDA";
        }
        if (tipoFiltro === "LOTE") {
            return ev.bandaId === Number(valorBanda) && ev.serialCerda === "LOTE_BANDA";
        }
        if (tipoFiltro === "CERDA") {
            const esCerda = ev.serialCerda !== "PROMEDIO_BANDA" && ev.serialCerda !== "LOTE_BANDA";
            return esCerda && (serialCerdaSel === "TODAS" || ev.serialCerda === serialCerdaSel);
        }
        return true;
    });

    const eventosPorFecha = new Map();
    eventosFiltrados.forEach(ev => {
        if (!eventosPorFecha.has(ev.fecha)) eventosPorFecha.set(ev.fecha, []);
        eventosPorFecha.get(ev.fecha).push(ev);
    });

    const primerDiaSemana = new Date(anio, mes, 1).getDay();
    const diasEnMes = new Date(anio, mes + 1, 0).getDate();
    const grid = document.getElementById("calendar-grid");
    grid.innerHTML = "";

    for (let i = 0; i < primerDiaSemana; i++) grid.innerHTML += `<div class="cal-day empty"></div>`;

    for (let dia = 1; dia <= diasEnMes; dia++) {
        const fechaIso = `${anio}-${String(mes + 1).padStart(2, "0")}-${String(dia).padStart(2, "0")}`;
        const eventosDelDia = eventosPorFecha.get(fechaIso) || [];
        const pillsHtml = eventosDelDia.map(ev =>
            `<div class="cal-event-pill" title="${ev.descripcion}">${ev.descripcion}</div>`
        ).join("");
        grid.innerHTML += `<div class="cal-day"><span class="cal-day-num">${dia}</span>${pillsHtml}</div>`;
    }

    const totalCeldas = primerDiaSemana + diasEnMes;
    const celdasRestantes = (7 - (totalCeldas % 7)) % 7;
    for (let i = 0; i < celdasRestantes; i++) grid.innerHTML += `<div class="cal-day empty"></div>`;
}

// ==========================================
// 8. INVENTARIO, SIMULADOR Y GASTOS GENERALES
// ==========================================
async function cargarInventario() {
    const res = await fetch(`${API_URL}/inventario`);
    if (!res.ok) return;
    const productos = await res.json();
    const contenedor = document.getElementById("lista-inventario");
    const selectProd = document.getElementById("consumo-inventarioId");
    contenedor.innerHTML = "";
    selectProd.innerHTML = '<option value="">Seleccione Producto...</option>';

    if (productos.length === 0) {
        contenedor.innerHTML = "<p>No hay productos en inventario.</p>";
        return;
    }

    productos.forEach(p => {
        selectProd.innerHTML += `<option value="${p.id}">${p.nombreProducto} (${p.unidadMedida})</option>`;
        contenedor.innerHTML += `
            <div class="card">
                <h3>${p.nombreProducto}</h3>
                <p><strong>Tipo:</strong> ${p.tipoProducto}</p>
                <p><strong>Stock:</strong> ${p.cantidadDisponible} ${p.unidadMedida}</p>
                <p><strong>Precio Unitario:</strong> $${p.precioUnitario}</p>
            </div>`;
    });
}

document.getElementById("form-nuevo-inventario").addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = {
        nombreProducto: document.getElementById("inv-nombre").value.trim(),
        tipoProducto: document.getElementById("inv-tipo").value,
        cantidadDisponible: Number(document.getElementById("inv-cantidad").value),
        unidadMedida: document.getElementById("inv-unidad").value,
        precioUnitario: Number(document.getElementById("inv-precio").value)
    };
    const res = await fetch(`${API_URL}/inventario`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        notificar(`Error guardando producto: ${await extraerMensajeError(res)}`);
        return;
    }
    e.target.reset();
    await cargarInventario();
    notificar("✅ Producto registrado en el inventario.");
});

async function simularConsumo() {
    const inventarioId = document.getElementById("consumo-inventarioId").value;
    const cantidad = document.getElementById("consumo-cantidad").value;
    const etiqueta = document.getElementById("resultado-simulacion");

    if (!inventarioId || !cantidad) {
        notificar("⚠️ Seleccione un producto e ingrese una cantidad.");
        return;
    }

    const res = await fetch(`${API_URL}/inventario/simular-consumo?inventarioId=${inventarioId}&cantidadRequerida=${cantidad}`);
    if (!res.ok) {
        etiqueta.style.color = "crimson";
        etiqueta.textContent = `Error: ${await extraerMensajeError(res)}`;
        return;
    }
    const sim = await res.json();
    etiqueta.style.color = sim.stockSuficiente ? "#1e6f50" : "crimson";
    etiqueta.textContent = sim.stockSuficiente
        ? `✅ Stock suficiente (${sim.stockActual} disp.). Costo estimado: $${sim.costoTotalEstimado}`
        : `⚠️ Stock insuficiente. Faltan ${sim.faltante} unidades. Costo requerido: $${sim.costoTotalEstimado}`;
}

document.getElementById("form-consumo").addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = {
        bandaId: Number(document.getElementById("consumo-bandaId").value),
        inventarioId: Number(document.getElementById("consumo-inventarioId").value),
        cantidadUsada: Number(document.getElementById("consumo-cantidad").value),
        descripcionProceso: document.getElementById("consumo-proceso").value.trim()
    };
    const res = await fetch(`${API_URL}/inventario/consumir`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        notificar(`Error aplicando consumo: ${await extraerMensajeError(res)}`);
        return;
    }
    document.getElementById("resultado-simulacion").textContent = "✅ Consumo aplicado y prorrateado a la banda.";
    e.target.reset();
    await cargarInventario();
});

let gastosFiltrados = [];
let gastoEditandoId = null;

function editarGasto(id) {
    const g = gastosFiltrados.find(x => x.id === id);
    if (!g) return;
    gastoEditandoId = id;
    document.getElementById("gasto-serial").value = g.serialComprobante || "";
    document.getElementById("gasto-descripcion").value = g.descripcion;
    document.getElementById("gasto-valor").value = g.valor;
    document.getElementById("gasto-fecha").value = g.fechaGasto;
    document.getElementById("btn-guardar-gasto").textContent = "Guardar Cambios";
    document.getElementById("btn-cancelar-edicion-gasto").classList.remove("hidden");
    document.getElementById("form-gasto").scrollIntoView({ behavior: "smooth" });
}

function cancelarEdicionGasto() {
    gastoEditandoId = null;
    document.getElementById("form-gasto").reset();
    document.getElementById("btn-guardar-gasto").textContent = "Guardar Gasto";
    document.getElementById("btn-cancelar-edicion-gasto").classList.add("hidden");
}

document.getElementById("form-gasto").addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = {
        serialComprobante: document.getElementById("gasto-serial").value.trim() || null,
        descripcion: document.getElementById("gasto-descripcion").value.trim(),
        valor: Number(document.getElementById("gasto-valor").value),
        fechaGasto: document.getElementById("gasto-fecha").value
    };
    const editando = gastoEditandoId !== null;
    const res = await fetch(editando ? `${API_URL}/gastos/${gastoEditandoId}` : `${API_URL}/gastos`, {
        method: editando ? "PUT" : "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload)
    });
    if (!res.ok) {
        notificar(`Error guardando gasto: ${await extraerMensajeError(res)}`);
        return;
    }
    cancelarEdicionGasto();
    notificar(editando ? "✅ Gasto modificado correctamente." : "✅ Gasto operativo registrado correctamente.");
    // Si hay un rango consultado, se refresca para ver el cambio.
    if (document.getElementById("filtro-gasto-inicio").value && document.getElementById("filtro-gasto-fin").value) {
        await filtrarGastos();
    }
});

function seleccionarMesGastos() {
    const mes = document.getElementById("filtro-gasto-mes").value; // formato AAAA-MM
    if (!mes) return;
    const [anio, numMes] = mes.split("-").map(Number);
    const ultimoDia = new Date(anio, numMes, 0).getDate();
    document.getElementById("filtro-gasto-inicio").value = `${mes}-01`;
    document.getElementById("filtro-gasto-fin").value = `${mes}-${String(ultimoDia).padStart(2, "0")}`;
    filtrarGastos();
}

async function filtrarGastos() {
    const inicio = document.getElementById("filtro-gasto-inicio").value;
    const fin = document.getElementById("filtro-gasto-fin").value;
    if (!inicio || !fin) {
        notificar("⚠️ Seleccione fecha de inicio y fecha de fin.");
        return;
    }

    const res = await fetch(`${API_URL}/gastos/filtrar?inicio=${encodeURIComponent(inicio)}&fin=${encodeURIComponent(fin)}`);
    if (!res.ok) {
        notificar(`Error consultando gastos: ${await extraerMensajeError(res)}`);
        return;
    }
    gastosFiltrados = await res.json();
    const contenedor = document.getElementById("lista-gastos");
    const total = gastosFiltrados.reduce((suma, g) => suma + Number(g.valor || 0), 0);
    document.getElementById("total-gastos").textContent =
        `Total del ${inicio} al ${fin}: ${formatearDinero(total)} (${gastosFiltrados.length} gasto(s))`;

    if (gastosFiltrados.length === 0) {
        contenedor.innerHTML = "<p>No se encontraron gastos en ese rango de fechas.</p>";
        return;
    }

    contenedor.innerHTML = gastosFiltrados.map(g => `
        <div class="card">
            <h3>${formatearDinero(g.valor)}</h3>
            <p><strong>Concepto:</strong> ${esc(g.descripcion)}</p>
            <p><strong>Fecha:</strong> ${esc(g.fechaGasto)}</p>
            <p><strong>Comprobante:</strong> ${esc(g.serialComprobante || "N/A")}</p>
            <button class="btn-secondary" style="width:100%; margin-top:0.5rem;" onclick="editarGasto(${g.id})">✏️ Modificar</button>
        </div>`).join("");
}

function cerrarModal(idModal) {
    document.getElementById(idModal).classList.add("hidden");
}