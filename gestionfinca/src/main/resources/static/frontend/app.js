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

// Fecha de hoy en Colombia. (valueAsDate usa hora UTC: después de las 7 p. m. ponía la fecha de mañana.)
function fechaDeHoy() {
    const d = new Date();
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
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
    return capitalizado;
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
    caja.textContent = `📅 Parto estimado: ${formatearFechaConDiaSemana(`${yyyy}-${mm}-${dd}`)}`;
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
    document.getElementById("btn-accion-principal").classList.toggle("hidden", !esCerdas);

    const titulos = {
        calendario: "Calendario",
        cerdas: "Control de Cerdas y Bandas",
        lotes: "Lotes de Lechones, Cuido y Procesos",
        estadisticas: "Estadísticas por Lotes y Cerda",
        inventario: "Inventario y Simulador de Consumo",
        gastos: "Control de Gastos Operativos",
        papelera: "Papelera de Cerdas"
    };
    document.getElementById("titulo-seccion").textContent = titulos[seccion];

    if (seccion === "calendario") cargarEventosCalendario();
    if (seccion === "lotes") cargarLotes();
    if (seccion === "estadisticas") {
        actualizarSelectoresEstadisticas();
        cambiarModoEstadistica("LOTES");
    }
    if (seccion === "inventario") cargarInventario();
    if (seccion === "papelera") { cargarPapelera(); cargarPapeleraLotes(); }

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
// 2. BANDAS FIJAS Y FILTROS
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

        const opciones = bandasGlobales.map(b => `<option value="${b.id}">${b.nombreBanda}</option>`).join("");
        selectModal.innerHTML = '<option value="">Sin banda</option>' + opciones;
        selectConsumo.innerHTML = '<option value="">Seleccione Banda...</option>' + opciones;
        selectReceloBanda.innerHTML = '<option value="">Sin banda</option>' + opciones;
        selectTrasladoBanda.innerHTML = '<option value="">Sin banda</option>' + opciones;

        filtroDiv.innerHTML = `
            <label class="banda-chip">
                <input type="checkbox" id="chk-todas-bandas" value="TODAS" checked onchange="seleccionarTodasBandas(this)"> Todas las Bandas
            </label>`;

        [...bandasGlobales, { id: 0, nombreBanda: "Sin banda" }].forEach(b => {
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

function alternarVacias() {
    const filtro = document.getElementById("filtro-estado");
    filtro.value = filtro.value === "VACIA" ? "TODOS" : "VACIA";
    aplicarFiltrosCerdas();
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
        const cumpleBanda = setBandas.size === 0 || setBandas.has(c.bandaId ?? 0);
        const claveCerda = normalizarClaveBusqueda(c.serial);
        const cumpleSerial = !claveBuscada || claveCerda.includes(claveBuscada);
        const cumpleEstado = estadoFiltro === "TODOS" || c.estado === estadoFiltro;
        return cumpleBanda && cumpleSerial && cumpleEstado;
    });

    document.getElementById("contador-cerdas").textContent = `Mostrando ${filtradas.length} de ${cerdasGlobales.length} cerdas`;
    document.getElementById("btn-ver-vacias").textContent = estadoFiltro === "VACIA"
        ? "Ver todas"
        : `Ver solo vacías: ${cerdasGlobales.filter(c => c.estado === "VACIA").length}`;
    renderizarCerdas(filtradas);
}

// ==========================================
// 3. AUTOCOMPLETADO Y VALIDACIÓN DE JAULAS Y PARIDERAS
// ==========================================
function obtenerSetUbicacionesOcupadas() {
    const ocupados = new Set();
    cerdasGlobales.forEach(c => {
        const u = c.ubicacion.toUpperCase().trim();
        ocupados.add(u);
        ocupados.add(u.replace(/\s+/g, ""));
    });
    lotesGlobales.forEach(l => {
        const u = l.ubicacion.toUpperCase().trim();
        ocupados.add(u);
        ocupados.add(u.replace(/\s+/g, ""));
    });
    return ocupados;
}

function actualizarDatalistsGlobales() {
    const ocupados = obtenerSetUbicacionesOcupadas();
    let opcionesJaulas = "";
    let opcionesParideras = "";

    for (let i = 1; i <= 200; i++) {
        const nombre = `JAULA ${i}`;
        if (!ocupados.has(nombre) && !ocupados.has(`JAULA${i}`)) {
            opcionesJaulas += `<option value="${nombre}">Libre</option>`;
        }
    }

    for (let j = 1; j <= 40; j++) {
        const nombreP = `PARIDERA ${j}`;
        if (!ocupados.has(nombreP) && !ocupados.has(`PARIDERA${j}`)) {
            opcionesParideras += `<option value="${nombreP}">Libre</option>`;
        }
    }

    document.getElementById("dl-jaulas-solo").innerHTML = opcionesJaulas;
    document.getElementById("dl-parideras-solo").innerHTML = opcionesParideras;
    document.getElementById("dl-jaulas-con-parideras").innerHTML = opcionesJaulas + opcionesParideras;

    document.getElementById("dl-seriales-cerdas").innerHTML = cerdasGlobales
        .map(c => `<option value="${c.serial}">${c.nombreBanda} · ${c.estado} · ${c.ubicacion}</option>`)
        .join("");

    const selFiltroCerda = document.getElementById("filtro-cerda-select");
    if (selFiltroCerda) {
        const previo = selFiltroCerda.value;
        selFiltroCerda.innerHTML = '<option value="">Todas las Cerdas</option>' +
            cerdasGlobales.map(c => `<option value="${c.serial}">${c.serial} · ${c.nombreBanda} · ${c.ubicacion}</option>`).join("");
        if (previo) selFiltroCerda.value = previo;
    }

    const selTrasladoCerda = document.getElementById("tg-serial");
    if (selTrasladoCerda) {
        selTrasladoCerda.innerHTML = cerdasGlobales.length === 0
            ? '<option value="">No hay cerdas registradas</option>'
            : cerdasGlobales.map(c => `<option value="${c.serial}">${c.serial} · ${c.nombreBanda} · ${c.ubicacion}</option>`).join("");
    }

    actualizarSelectoresEstadisticas();
}

function actualizarSelectoresEstadisticas() {
    const selLote = document.getElementById("est-select-lote");
    if (selLote) {
        const previo = selLote.value;
        selLote.innerHTML = '<option value="">Seleccione un Lote...</option>' +
            lotesGlobales.map(l => `<option value="${l.id}">${l.serialLote} · ${l.nombreBanda} · ${l.estado || "ABIERTO"}</option>`).join("");
        if (previo) selLote.value = previo;
    }

    const selCerda = document.getElementById("est-select-cerda");
    if (selCerda) {
        const previo = selCerda.value;
        selCerda.innerHTML = '<option value="">Seleccione una Cerda...</option>' +
            cerdasGlobales.map(c => `<option value="${c.serial}">${c.serial} · ${c.nombreBanda} · ${c.ubicacion}</option>`).join("");
        if (previo) selCerda.value = previo;
    }
}

function normalizarYValidarJaula(valorCrudo, permitirParideras = false) {
    let val = valorCrudo.trim().toUpperCase();
    val = val.replace(/^CORRAL/, "JAULA"); // por si alguien escribe el nombre anterior
    if (/^\d+$/.test(val)) val = `JAULA ${val}`;
    else if (/^JAULA\d+$/.test(val)) val = val.replace("JAULA", "JAULA ");
    else if (/^PARIDERA\d+$/.test(val)) val = val.replace("PARIDERA", "PARIDERA ");

    const matchJaula = val.match(/^JAULA (\d+)$/);
    const matchParidera = val.match(/^PARIDERA (\d+)$/);

    const esJaulaValida = matchJaula && Number(matchJaula[1]) >= 1 && Number(matchJaula[1]) <= 200;
    const esParideraValida = permitirParideras && matchParidera && Number(matchParidera[1]) >= 1 && Number(matchParidera[1]) <= 40;

    if (!esJaulaValida && !esParideraValida) {
        notificar(permitirParideras
            ? "⚠️ Ubicación inválida. Escriba o elija entre JAULA 1 a 200 o PARIDERA 1 a 40."
            : "⚠️ Jaula inválida. Escriba o elija entre JAULA 1 y JAULA 200.");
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
            // Primero se escoge la banda; con la banda puesta aparece el producto.
            controlesCiclo = c.bandaId
                ? `<button class="btn-warning" onclick="abrirModalProducto('${c.serial}', 'iniciar-producto')">
                       💊 Aplicar Producto Oral
                   </button>`
                : `<button class="btn-warning" onclick="abrirModalTrasladoGeneral('${c.serial}')">
                       🏷️ Cambiar de Banda
                   </button>`;
        } else if (c.estado === "CON_PRODUCTO") {
            const diasProd = calcularDiasTranscurridos(c.fechaInicioProducto);
            controlesCiclo = `
                <p style="margin-top:0.5rem; font-size:0.85rem;"><strong>Inicio producto:</strong> ${c.fechaInicioProducto || "Sin fecha"} · ${diasProd} días</p>
                <p style="font-size:0.85rem;"><strong>Se quita:</strong> ${c.fechaFinProducto || "Sin fecha"}</p>
                <button class="btn-danger" onclick="abrirModalProducto('${c.serial}', 'detener-producto')">
                    🛑 Quitar Producto y Entrar en Calor
                </button>`;
        } else if (c.estado === "EN_CALOR") {
            const diasCalor = calcularDiasTranscurridos(c.fechaInicioCalor);
            controlesCiclo = `
                <p style="margin-top:0.5rem; font-size:0.85rem;"><strong>En calor desde:</strong> ${c.fechaInicioCalor || "Hoy"} · ${diasCalor} días</p>
                <button class="btn-primary" style="width:100%; margin-top:0.5rem;" onclick="abrirModalInseminacion('${c.serial}')">
                    💉 Registrar Inseminación
                </button>
                <button class="btn-secondary" style="width:100%; margin-top:0.4rem; font-size:0.8rem;" onclick="ejecutarAccionDirectaCerda('${c.serial}', 'cancelar-calor')">
                    ↩️ Deshacer Calor
                </button>`;
        } else if (c.estado === "INSEMINADA") {
            controlesCiclo = `
                <button class="btn-primary" style="width:100%; margin-top:0.5rem;" onclick="abrirModalRecelo('${c.serial}', 1)">
                    🔍 Validar Recelo 1, día 19
                </button>`;
        } else if (c.estado === "GESTACION") {
            const enParidera = c.ubicacion.toUpperCase().startsWith("PARIDERA");
            if (recelos < 2) {
                controlesCiclo = `
                    <button class="btn-primary" style="width:100%; margin-top:0.5rem;" onclick="abrirModalRecelo('${c.serial}', 2)">
                        🔍 Validar Recelo 2, día 39
                    </button>`;
            } else if (!enParidera) {
                controlesCiclo = `
                    <button class="btn-warning" onclick="abrirModalTraslado('${c.serial}')">
                        🏥 Trasladar a Paridera, día 110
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
                    🐽 Destetar y Pesar
                </button>`;
        }

        const infoPartoEstimado = c.fechaPartoEstimado
            ? `<p style="font-size:0.85rem; color:#065f46; margin-top:0.35rem;"><strong>📅 Parto Estimado:</strong> ${formatearFechaConDiaSemana(c.fechaPartoEstimado)}</p>`
            : "";

        contenedor.innerHTML += `
            <div class="card">
                <div class="card-header-flex">
                    <h3>${esc(c.serial)}</h3>
                    <div class="card-acciones">
                        <button class="btn-accion btn-edit-icon" onclick="abrirEdicionCerda('${c.serial}')" title="Cambiar datos, estado, inseminaciones y partos"><span class="icono">✏️</span>Editar</button>
                        <button class="btn-accion btn-delete-icon" onclick="eliminarCerda('${c.serial}')" title="Enviar a la papelera"><span class="icono">🗑️</span>Eliminar</button>
                    </div>
                </div>
                <p><strong>Ubicación:</strong> ${esc(c.ubicacion)}</p>
                <p><strong>Banda:</strong> ${esc(c.nombreBanda)}</p>
                <p><strong>Partos:</strong> ${c.totalPartos}</p>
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
    document.getElementById("nc-fecha-producto").value = fechaDeHoy();
    document.getElementById("nc-fecha-calor").value = fechaDeHoy();
    document.getElementById("nc-ins-fecha").value = fechaDeHoy();
    mostrarEstimadoParto("nc-ins-fecha", "nc-estimado-parto");
    document.getElementById("nc-parto-fecha").value = fechaDeHoy();
    document.getElementById("nc-parto-crias-container").innerHTML = "";
    actualizarCamposDinamicosNuevaCerda();
    document.getElementById("modal-cerda").classList.remove("hidden");
}

document.getElementById("form-cerda").addEventListener("submit", async (e) => {
    e.preventDefault();
    const serial = document.getElementById("serial").value.trim().toUpperCase();
    const ubicacionValidada = normalizarYValidarJaula(document.getElementById("ubicacion").value, true);
    if (!ubicacionValidada) return;

    const estadoElegido = document.getElementById("estado").value;
    const bandaId = Number(document.getElementById("bandaId").value);
    if (!bandaId && estadoElegido !== "VACIA") {
        notificar("⚠️ Escoge la banda. Solo una cerda vacía puede quedar sin banda.");
        return;
    }

    if (estadoElegido === "CON_PRODUCTO"
        && (!document.getElementById("nc-fecha-producto").value || !document.getElementById("nc-fecha-fin-producto").value)) {
        notificar("⚠️ Indica la fecha en que empezó el producto y la fecha en que se quita.");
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
        bandaId: bandaId || null,
        partosPrevios: Number(document.getElementById("nc-partos-previos").value),
        estadoActual: estadoElegido
    };

    if (estadoElegido === "CON_PRODUCTO") {
        payload.fechaInicioProducto = document.getElementById("nc-fecha-producto").value;
        payload.fechaFinProducto = document.getElementById("nc-fecha-fin-producto").value;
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
            costoInseminacion: costoTexto === "" ? null : Number(costoTexto),
            observaciones: document.getElementById("nc-ins-obs").value.trim()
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
/** Sin serial abre el traslado general; con serial va directo al cambio de banda de esa cerda. */
function abrirModalTrasladoGeneral(serial = null) {
    if (cerdasGlobales.length === 0) {
        notificar("⚠️ Primero debes registrar al menos una cerda.");
        return;
    }
    actualizarDatalistsGlobales();
    document.getElementById("tg-tipo").value = serial ? "BANDA" : "JAULA";
    if (serial) document.getElementById("tg-serial").value = serial;
    document.getElementById("tg-nueva-jaula").value = "";
    toggleCamposTrasladoGeneral();
    document.getElementById("modal-traslado-general").classList.remove("hidden");
}

function toggleCamposTrasladoGeneral() {
    const tipo = document.getElementById("tg-tipo").value;
    document.getElementById("tg-box-jaula").classList.toggle("hidden", tipo !== "JAULA");
    document.getElementById("tg-box-banda").classList.toggle("hidden", tipo !== "BANDA");
    actualizarAvisoTrasladoBanda();
}

function actualizarAvisoTrasladoBanda() {
    const cerda = cerdasGlobales.find(c => c.serial === document.getElementById("tg-serial").value);
    const estado = cerda?.estado;
    document.getElementById("tg-aviso").textContent =
        estado === "LACTANCIA" ? "Esta cerda ya parió: no puede cambiar de banda hasta que se destete."
        : estado === "VACIA" ? `Ahora está en: ${cerda.nombreBanda}.`
        : `Ahora está en ${cerda?.nombreBanda}. Al cambiarla vuelve a vacía para aplicarle el producto otra vez.`;
}

document.getElementById("form-traslado-general").addEventListener("submit", async (e) => {
    e.preventDefault();
    const serial = document.getElementById("tg-serial").value;
    const tipo = document.getElementById("tg-tipo").value;

    if (!serial) return;

    if (tipo === "JAULA") {
        const nuevaUbicacion = normalizarYValidarJaula(document.getElementById("tg-nueva-jaula").value, true);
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
        const cerda = cerdasGlobales.find(c => c.serial === serial);
        if (cerda && (cerda.estado === "INSEMINADA" || cerda.estado === "GESTACION")) {
            const seguro = await confirmar({
                titulo: `${serial} está preñada o inseminada`,
                mensaje: "Si cambia de banda vuelve a vacía y su inseminación actual queda como fallo.",
                textoAceptar: "Cambiar de banda", peligro: true
            });
            if (!seguro) return;
        }
        const res = await fetch(`${API_URL}/cerdas/${encodeURIComponent(serial)}/cambiar-banda${nuevaBandaId ? `?nuevaBandaId=${nuevaBandaId}` : ""}`, {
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
        contenedor.innerHTML = "<p>No hay cerdas en la papelera.</p>";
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
                <p style="color:var(--danger); font-weight:700;">Se borra definitivamente en ${diasRestantes === 1 ? "1 día" : `${diasRestantes} días`}, el ${esc(c.fechaBorradoDefinitivo)}</p>
                <button class="btn-primary" style="width:100%; margin-top:0.5rem;" onclick="restaurarCerda('${c.serial}')">↩️ Restaurar</button>
                <button class="btn-danger" onclick="eliminarCerdaDefinitivo('${c.serial}')">🗑️ Borrar ya, sin deshacer</button>
            </div>`;
    }).join("");
}

async function restaurarCerda(serial, nuevaUbicacion = null) {
    let url = `${API_URL}/cerdas/${encodeURIComponent(serial)}/restaurar`;
    if (nuevaUbicacion) url += `?nuevaUbicacion=${encodeURIComponent(nuevaUbicacion)}`;

    const res = await fetch(url, { method: "PUT" });
    if (!res.ok) {
        const mensaje = await extraerMensajeError(res);
        // Si otra cerda ocupó su jaula mientras estaba en la papelera, se pide una nueva.
        if (mensaje.includes("ocupada")) {
            const otra = await pedirTexto({
                titulo: "Ubicación ocupada",
                mensaje: `${mensaje}\n\nEscribe la nueva ubicación para ${serial}:`,
                placeholder: "Ej: JAULA 12 o PARIDERA 3",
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
    document.getElementById("prod-fecha").value = fechaDeHoy();

    const esIniciar = accion === "iniciar-producto";
    document.getElementById("prod-modal-titulo").textContent = esIniciar
        ? "💊 Aplicar Producto Oral"
        : "🛑 Quitar Producto y Entrar en Calor";
    document.getElementById("prod-fecha-label").textContent = esIniciar
        ? "Fecha en que se empieza a aplicar el producto:"
        : "Fecha en que se deja de aplicar el producto:";

    document.getElementById("prod-fin-caja").classList.toggle("hidden", !esIniciar);
    document.getElementById("prod-fecha-fin").required = esIniciar;
    document.getElementById("prod-fecha-fin").value = "";
    document.getElementById("modal-producto").classList.remove("hidden");
}

document.getElementById("form-producto").addEventListener("submit", async (e) => {
    e.preventDefault();
    const serial = document.getElementById("prod-serial").value;
    const accion = document.getElementById("prod-accion").value;
    const fecha = document.getElementById("prod-fecha").value;

    const res = await fetch(`${API_URL}/cerdas/${encodeURIComponent(serial)}/${accion}?fecha=${fecha}`
        + (accion === "iniciar-producto" ? `&fechaFin=${document.getElementById("prod-fecha-fin").value}` : ""), {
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
    document.getElementById("recelo-titulo").textContent = `Validar Recelo ${numeroRecelo}, día ${numeroRecelo === 1 ? 19 : 39}`;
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

    // Aviso si todavía no han pasado los días del recelo (19 o 39 desde la inseminación).
    const cerda = cerdasGlobales.find(c => c.serial === serial);
    const diasRequeridos = numeroReceloActual === 1 ? 19 : 39;
    if (cerda && cerda.fechaUltimaInseminacion) {
        const diasPasados = calcularDiasTranscurridos(cerda.fechaUltimaInseminacion);
        if (diasPasados < diasRequeridos) {
            const seguir = await confirmar({
                titulo: `El recelo ${numeroReceloActual} aún no llega`,
                mensaje: `Lleva ${diasPasados} días desde la inseminación y el recelo es al día ${diasRequeridos}.\n\n¿Seguro que deseas registrarlo ya?`,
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
    document.getElementById("ins-fecha").value = fechaDeHoy();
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
        costoInseminacion: document.getElementById("ins-costo").value === "" ? null : Number(document.getElementById("ins-costo").value),
        observaciones: document.getElementById("ins-obs").value.trim()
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
                <div class="fila-cria-campos">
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
                    <input type="number" step="1" min="50" class="cria-peso" placeholder="Peso en gramos" title="Déjalo vacío si no se pesó">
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
    document.getElementById("parto-fecha").value = fechaDeHoy();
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
            contenedor.innerHTML = "<p>Aún no hay lotes creados. Se generarán automáticamente cuando las cerdas de una banda comiencen a parir.</p>";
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
                        <span class="badge" style="${badgeColor}">${estadoLote === "CERRADO" ? "🔒 CERRADO" : "🟢 ABIERTO"}</span>
                    </div>
                    <div class="card-acciones card-toolbar">
                        <button class="btn-accion btn-edit-icon" onclick="abrirEdicionLote(${l.id})" title="Corregir ubicación y datos de los cerdos"><span class="icono">✏️</span>Editar</button>
                        <button class="btn-accion btn-delete-icon" onclick="eliminarLote(${l.id})" title="Enviar a la papelera"><span class="icono">🗑️</span>Eliminar</button>
                    </div>
                    <p><strong>Banda Origen:</strong> ${l.nombreBanda}</p>
                    <p><strong>Ubicación:</strong> ${l.ubicacion}</p>
                    <p><strong>Lechones Vivos:</strong> ${l.cantidadCerdosActual}</p>
                    <p><strong>Peso al nacer:</strong> ${l.nacimiento.pesados ? `${enKilos(l.nacimiento.pesoTotal)} · promedio ${enGramos(l.nacimiento.pesoPromedio)}` : "Sin pesar"}</p>
                    <p><strong>Peso al destete:</strong> ${l.destete.pesados ? `${enKilos(l.destete.pesoTotal)} · promedio ${enKilos(l.destete.pesoPromedio)}` : "Sin pesar"}</p>
                    <p><strong>Total Gasto Lote:</strong> $${costoTotal}</p>
                    <p><strong>Costo por Cerdo:</strong> $${costoUnit}</p>
                    <div style="background:#f9fafb; border:1px solid var(--border); border-radius:6px; padding:0.5rem; margin-top:0.6rem; font-size:0.78rem; color:#374151;">
                        <strong>📅 Cronograma después del parto:</strong><br>
                        · Día 1: DHA · Día 7: Concentrado F1<br>
                        · Día 12: Vacuna Parvo · Día 19: Vacunas + Chapetas<br>
                        · Día 21: Destete con Antibiótico
                    </div>
                    <button class="btn-primary" style="width:100%; margin-top:0.5rem;" onclick="abrirModalCuidoLote(${l.id}, '${l.serialLote}', ${l.bandaId}, '${l.nombreBanda}')">
                        🌾 Aplicar Cuido / Proceso al Lote
                    </button>
                    <button class="btn-info" onclick="abrirModalTrasladoLechones(${l.id}, '${l.serialLote}')">
                        🔄 Trasladar Cerdos a Otra Cerda
                    </button>
                    <button class="btn-danger" onclick="abrirModalBajaLechon(${l.id}, '${l.serialLote}')">
                        ➖ Registrar Muerte de un Cerdo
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

async function abrirModalCuidoLote(loteId, serialLote, bandaId, nombreBanda) {
    const res = await fetch(`${API_URL}/inventario`);
    if (res.ok) {
        const productos = await res.json();
        const select = document.getElementById("cuido-inventarioId");
        select.innerHTML = '<option value="">Seleccione Producto...</option>' +
            productos.map(p => `<option value="${p.id}">${p.nombreProducto} · Stock: ${p.cantidadDisponible} ${p.unidadMedida}</option>`).join("");
    }
    document.getElementById("cuido-lote-info").value = `${serialLote} · ${nombreBanda}`;
    document.getElementById("cuido-bandaId").value = bandaId;
    document.getElementById("cuido-loteId").value = loteId;
    document.getElementById("modal-cuido-lote").classList.remove("hidden");
}

document.getElementById("form-cuido-lote").addEventListener("submit", async (e) => {
    e.preventDefault();
    const payload = {
        bandaId: Number(document.getElementById("cuido-bandaId").value),
        loteId: Number(document.getElementById("cuido-loteId").value),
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

// ==========================================
// 6. ESTADÍSTICAS POR LOTE (ver lechones.js) Y POR CERDA
// ==========================================
function cambiarModoEstadistica(modo) {
    document.getElementById("tab-est-lotes").className = modo === "LOTES" ? "btn-primary" : "btn-secondary";
    document.getElementById("tab-est-cerdas").className = modo === "CERDAS" ? "btn-primary" : "btn-secondary";

    document.getElementById("selector-est-lotes").classList.toggle("hidden", modo !== "LOTES");
    document.getElementById("selector-est-cerdas").classList.toggle("hidden", modo !== "CERDAS");

    actualizarSelectoresEstadisticas();

    if (modo === "LOTES") {
        const sel = document.getElementById("est-select-lote");
        if (!sel.value && lotesGlobales.length > 0) sel.value = lotesGlobales[0].id;
        if (sel.value) cargarEstadisticasPorLote();
        else {
            destruirGraficasPrevias();
            document.getElementById("resultado-estadisticas").innerHTML = `<div class="card"><p>Aún no hay lotes creados.</p></div>`;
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
            <p><strong>Calidad Maternal:</strong> <span class="badge">${est.calidad}</span> ${esc(est.motivoBajaCalidad || "")}</p>
        </div>

        <h3 style="margin-bottom:0.6rem;">🔢 Cantidades Históricas</h3>
        <div class="kpi-grid">
            <div class="kpi-card"><span>Inseminaciones</span><strong>${est.totalInseminaciones}</strong></div>
            <div class="kpi-card"><span>Ins. Exitosas / Fallidas</span><strong>${est.inseminacionesExitosas} / ${est.inseminacionesFallidas}</strong></div>
            <div class="kpi-card"><span>Partos en total</span><strong>${est.partosPrevios + est.totalPartos}</strong></div>
            <div class="kpi-card"><span>Partos antes del sistema</span><strong>${est.partosPrevios}</strong></div>
            <div class="kpi-card"><span>Total Crías Nacidas</span><strong>${est.totalCriasNacidas}</strong></div>
            <div class="kpi-card"><span>Nacidos Vivos</span><strong>${est.totalNacidosVivos}</strong></div>
            <div class="kpi-card"><span>Nacidos muertos</span><strong>${est.totalNacidosMuertos}</strong></div>
            <div class="kpi-card"><span>Sacrificados</span><strong>${est.totalSacrificados}</strong></div>
            <div class="kpi-card"><span>Momias</span><strong>${est.totalMomias}</strong></div>
        </div>

        <h3 style="margin:1rem 0 0.6rem;">📈 Porcentajes y Promedios</h3>
        <div class="kpi-grid">
            <div class="kpi-card"><span>Efectividad Inseminación</span><strong>${est.porcentajeEfectividadInseminacion}%</strong></div>
            <div class="kpi-card"><span>Tasa Supervivencia</span><strong>${est.porcentajeSupervivencia}%</strong></div>
            <div class="kpi-card"><span>Tasa Mortalidad</span><strong>${est.porcentajeMortalidad}%</strong></div>
            <div class="kpi-card"><span>Prom. Camada Total</span><strong>${est.promedioTotalNacidosPorParto}</strong></div>
            <div class="kpi-card"><span>Prom. Vivos / Parto</span><strong>${est.promedioVivosPorParto}</strong></div>
            <div class="kpi-card"><span>Prom. Bajas / Parto</span><strong>${est.promedioBajasPorParto}</strong></div>
            <div class="kpi-card"><span>Peso Prom. Nacer</span><strong>${est.pesoPromedioGeneral > 0 ? `${est.pesoPromedioGeneral} g` : "Sin pesar"}</strong></div>
            </div>

        <h3 style="margin:1rem 0 0.6rem;">Muertes que cuentan para la madre</h3>
        <div class="kpi-grid">
            <div class="kpi-card"><span>Total</span><strong>${est.lechonesMuertosPorMadre}</strong></div>
            <div class="kpi-card"><span>Promedio por parto</span><strong>${est.promedioMuertosPorMadrePorParto}</strong></div>
            ${Object.entries(est.muertesPorCausa).map(([causa, n]) =>
                `<div class="kpi-card"><span>${CAUSAS_MUERTE[causa]}</span><strong>${n}</strong></div>`).join("")}
        </div>

        <div class="charts-grid" style="margin-top:1.5rem;">
            <div class="chart-box">
                <h4>📊 Rendimiento por Parto</h4>
                ${est.historialPartos.length === 0
                    ? `<p style="color:#64748b;">Sin partos registrados para graficar.</p>`
                    : `<canvas id="chart-cerda-barras"></canvas>`}
            </div>
            <div class="chart-box">
                <h4>🥧 Distribución Total de Crías</h4>
                ${est.totalCriasNacidas === 0
                    ? `<p style="color:#64748b;">Sin crías registradas para distribuir.</p>`
                    : `<canvas id="chart-cerda-pastel"></canvas>`}
            </div>
        </div>

        <div class="table-wrapper" style="max-height: 340px; overflow-y: auto;">
            <h3>💉 Historial de Inseminaciones</h3>
            <table class="erp-table">
                <thead><tr><th>Fecha</th><th>Jornada</th><th>Responsable</th><th>Semen</th><th>Costo</th><th>Parto Estimado</th><th>Resultado</th><th>Observación</th></tr></thead>
                <tbody>
                    ${est.historialInseminaciones.length === 0
                        ? `<tr><td colspan="8">Sin inseminaciones registradas.</td></tr>`
                        : est.historialInseminaciones.map(i => `
                            <tr>
                                <td>${i.fechaInseminacion}</td>
                                <td>${i.horario}</td>
                                <td>${esc(i.encargado)}</td>
                                <td>${esc(i.tipoSemen)}</td>
                                <td>${i.costoInseminacion != null ? formatearDinero(i.costoInseminacion) : "-"}</td>
                                <td><strong>${formatearFechaConDiaSemana(i.fechaPartoEstimado)}</strong></td>
                                <td>${i.estadoResultado}</td>
                                <td>${esc(i.observaciones)}</td>
                            </tr>`).join("")}
                </tbody>
            </table>
        </div>

        <div class="table-wrapper" style="max-height: 340px; overflow-y: auto;">
            <h3>🐽 Historial de Partos</h3>
            <table class="erp-table">
                <thead><tr><th>Fecha Parto</th><th>Vivos</th><th>Muertos</th><th>Sacrificados</th><th>Momias</th><th>Peso promedio</th><th>Observación</th></tr></thead>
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
                                <td>${p.pesoPromedioNacimiento > 0 ? `${p.pesoPromedioNacimiento} g` : "Sin pesar"}</td>
                                <td>${esc(p.observaciones)}</td>
                            </tr>`).join("")}
                </tbody>
            </table>
        </div>

        <div class="table-wrapper" style="max-height: 340px; overflow-y: auto;">
            <h3>⚖️ Historial de Destetes</h3>
            ${tablaDestetes(est.historialDestetes, false)}
        </div>
    `;

    if (typeof Chart !== "undefined") {
        if (est.historialPartos.length > 0) {
            const partosCronologicos = [...est.historialPartos].reverse();
            chartInstancia1 = new Chart(document.getElementById("chart-cerda-barras"), {
                type: "bar",
                data: {
                    labels: partosCronologicos.map((p, idx) => `Parto ${est.partosPrevios + idx + 1}, ${p.fechaPartoReal}`),
                    datasets: [
                        {
                            label: "Nacidos Vivos",
                            data: partosCronologicos.map(p => p.nacidosVivos),
                            backgroundColor: "#16a34a"
                        },
                        {
                            label: "Muertos, sacrificados y momias",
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
                                    return `${ctx.label}: ${valor}, ${pct}%`;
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
// 7. CALENDARIO MENSUAL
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
            : lotesGlobales.map(l => `<option value="${l.bandaId}">${l.serialLote} · ${l.nombreBanda}</option>`).join("");
    } else if (tipo === "CERDA") {
        selectCerda.classList.remove("hidden");
        selectCerda.innerHTML = '<option value="TODAS">Todas las Cerdas</option>' +
            cerdasGlobales.map(c => `<option value="${c.serial}">${c.serial} · ${c.nombreBanda} · ${c.ubicacion}</option>`).join("");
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
            `<div class="cal-event-pill" title="${esc(ev.descripcion)}">${esc(ev.descripcion)}</div>`
        ).join("");
        grid.innerHTML += `<div class="cal-day"><span class="cal-day-num">${dia}</span>${pillsHtml}</div>`;
    }

    const totalCeldas = primerDiaSemana + diasEnMes;
    const celdasRestantes = (7 - (totalCeldas % 7)) % 7;
    for (let i = 0; i < celdasRestantes; i++) grid.innerHTML += `<div class="cal-day empty"></div>`;
}

/**
 * Al imprimir sale solo el mes, en hoja horizontal. Se busca el tamaño más grande con el que
 * el mes completo cabe en una página carta; si hay demasiados eventos, usa las que necesite.
 */
const HOJA_ANCHO = 990, HOJA_ALTO = 720; // carta horizontal con márgenes de 8 mm, en px de CSS
window.addEventListener("beforeprint", () => {
    const seccion = document.getElementById("sec-calendario");
    if (seccion.classList.contains("hidden")) return;
    document.getElementById("cal-titulo-impreso").textContent = document.getElementById("cal-mes-anio").textContent;
    document.documentElement.classList.add("imprimiendo-calendario");
    for (let escala = 1; escala >= 0.5; escala -= 0.05) {
        seccion.style.zoom = escala;
        seccion.style.width = `${Math.floor(HOJA_ANCHO / escala)}px`;
        if (seccion.scrollHeight * escala <= HOJA_ALTO) break;
    }
    // Si sobra hoja, las semanas crecen para aprovecharla y dejar espacio para escribir.
    const sobra = HOJA_ALTO / seccion.style.zoom - seccion.scrollHeight;
    if (sobra > 0) {
        const semanas = document.querySelectorAll("#calendar-grid .cal-day").length / 7;
        seccion.style.setProperty("--alto-dia", `${88 + Math.floor(sobra / semanas)}px`);
    }
});
window.addEventListener("afterprint", () => {
    document.documentElement.classList.remove("imprimiendo-calendario");
    document.getElementById("sec-calendario").removeAttribute("style");
});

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
        selectProd.innerHTML += `<option value="${p.id}">${p.nombreProducto} · ${p.unidadMedida}</option>`;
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
        ? `✅ Stock suficiente: ${sim.stockActual} disponibles. Costo estimado: $${sim.costoTotalEstimado}`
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