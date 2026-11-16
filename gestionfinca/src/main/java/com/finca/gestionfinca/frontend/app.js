const API_URL = "http://localhost:8080/api";
let cerdasGlobales = [];

document.addEventListener("DOMContentLoaded", () => {
    cargarBandas();
    cargarCerdas();
});

// ==========================================
// 1. GESTIÓN DE BANDAS Y FILTRO LATERAL
// ==========================================
async function cargarBandas() {
    try {
        const res = await fetch(`${API_URL}/bandas`);
        if (!res.ok) return;
        const bandas = await res.json();

        const selectModal = document.getElementById("bandaId");
        const selectConsumo = document.getElementById("consumo-bandaId");
        const filtroDiv = document.getElementById("filtro-bandas");

        bandas.forEach(b => {
            const optionHtml = `<option value="${b.id}">${b.nombreBanda}</option>`;
            selectModal.innerHTML += optionHtml;
            selectConsumo.innerHTML += optionHtml;

            filtroDiv.innerHTML += `
                <label style="display:block; margin-top:8px;">
                    <input type="checkbox" class="chk-banda" value="${b.id}" onchange="filtrarPorBandas()"> ${b.nombreBanda}
                </label>`;
        });
    } catch (error) {
        console.error("Error cargando bandas:", error);
    }
}

function seleccionarTodasBandas(chkTodas) {
    if (chkTodas.checked) {
        document.querySelectorAll(".chk-banda").forEach(chk => chk.checked = false);
        renderizarCerdas(cerdasGlobales);
        if (!document.getElementById("sec-calendario").classList.contains("hidden")) {
            cargarCalendario();
        }
    }
}

function filtrarPorBandas() {
    const chkTodas = document.getElementById("chk-todas-bandas");
    const seleccionadas = Array.from(document.querySelectorAll(".chk-banda:checked")).map(chk => Number(chk.value));

    if (seleccionadas.length === 0) {
        chkTodas.checked = true;
        renderizarCerdas(cerdasGlobales);
    } else {
        chkTodas.checked = false;
        const bandasSet = new Set(seleccionadas);
        const filtradas = cerdasGlobales.filter(c => bandasSet.has(c.bandaId));
        renderizarCerdas(filtradas);
    }

    if (!document.getElementById("sec-calendario").classList.contains("hidden")) {
        cargarCalendario();
    }
}

// ==========================================
// 2. MÓDULO DE CERDAS
// ==========================================
async function cargarCerdas() {
    try {
        const res = await fetch(`${API_URL}/cerdas`);
        if (!res.ok) throw new Error("No se pudieron cargar las cerdas");
        cerdasGlobales = await res.json();
        filtrarPorBandas();
    } catch (error) {
        console.error("Error cargando cerdas:", error);
    }
}

function renderizarCerdas(lista) {
    const contenedor = document.getElementById("sec-cerdas");
    contenedor.innerHTML = "";

    if (lista.length === 0) {
        contenedor.innerHTML = "<p>No hay cerdas registradas para el filtro seleccionado.</p>";
        return;
    }

    lista.forEach(c => {
        contenedor.innerHTML += `
            <div class="card">
                <h3>${c.serial}</h3>
                <p><strong>Ubicación:</strong> ${c.ubicacion}</p>
                <p><strong>Banda:</strong> ${c.nombreBanda}</p>
                <p><strong>Calidad:</strong> ${c.calidad || "BUENA"}</p>
                <span class="badge">${c.estado}</span>
            </div>
        `;
    });
}

document.getElementById("form-cerda").addEventListener("submit", async (e) => {
    e.preventDefault();

    const payload = {
        serial: document.getElementById("serial").value.trim(),
        ubicacion: document.getElementById("ubicacion").value.trim(),
        estado: document.getElementById("estado").value,
        calidad: "BUENA",
        motivoBajaCalidad: null,
        bandaId: Number(document.getElementById("bandaId").value)
    };

    try {
        const res = await fetch(`${API_URL}/cerdas`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });

        if (!res.ok) {
            const err = await res.json();
            alert(`Error: ${err.message}`);
            return;
        }

        cerrarModal();
        e.target.reset();
        await cargarCerdas();
    } catch (error) {
        console.error("Error guardando cerda:", error);
        alert("Error de conexión con el backend.");
    }
});

// ==========================================
// 3. MÓDULO DE INVENTARIO Y SIMULADOR ERP
// ==========================================
async function cargarInventario() {
    try {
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
    } catch (error) {
        console.error("Error cargando inventario:", error);
    }
}

async function simularConsumo() {
    const inventarioId = document.getElementById("consumo-inventarioId").value;
    const cantidad = document.getElementById("consumo-cantidad").value;
    const etiquetaResultado = document.getElementById("resultado-simulacion");

    if (!inventarioId || !cantidad) {
        alert("Seleccione un producto e ingrese una cantidad para simular.");
        return;
    }

    try {
        const res = await fetch(`${API_URL}/inventario/simular-consumo?inventarioId=${inventarioId}&cantidadRequerida=${cantidad}`);
        if (!res.ok) {
            const err = await res.json();
            etiquetaResultado.style.color = "crimson";
            etiquetaResultado.textContent = `Error: ${err.message}`;
            return;
        }

        const sim = await res.json();
        if (sim.stockSuficiente) {
            etiquetaResultado.style.color = "#1e6f50";
            etiquetaResultado.textContent = `✅ Stock suficiente (${sim.stockActual} disp.). Costo estimado: $${sim.costoTotalEstimado}`;
        } else {
            etiquetaResultado.style.color = "crimson";
            etiquetaResultado.textContent = `⚠️ Stock insuficiente. Faltan ${sim.faltante} unidades. Costo requerido: $${sim.costoTotalEstimado}`;
        }
    } catch (error) {
        console.error("Error en simulación:", error);
    }
}

document.getElementById("form-consumo").addEventListener("submit", async (e) => {
    e.preventDefault();

    const payload = {
        bandaId: Number(document.getElementById("consumo-bandaId").value),
        inventarioId: Number(document.getElementById("consumo-inventarioId").value),
        cantidadUsada: Number(document.getElementById("consumo-cantidad").value),
        descripcionProceso: document.getElementById("consumo-proceso").value.trim()
    };

    try {
        const res = await fetch(`${API_URL}/inventario/consumir`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });

        if (!res.ok) {
            const err = await res.json();
            alert(`No se pudo aplicar el consumo: ${err.message}`);
            return;
        }

        document.getElementById("resultado-simulacion").textContent = "✅ Consumo aplicado y prorrateado a la banda.";
        e.target.reset();
        await cargarInventario();
    } catch (error) {
        console.error("Error aplicando consumo:", error);
    }
});

// ==========================================
// 4. MÓDULO DE GASTOS GENERALES
// ==========================================
document.getElementById("form-gasto").addEventListener("submit", async (e) => {
    e.preventDefault();

    const payload = {
        serialComprobante: document.getElementById("gasto-serial").value.trim() || null,
        descripcion: document.getElementById("gasto-descripcion").value.trim(),
        valor: Number(document.getElementById("gasto-valor").value),
        fechaGasto: document.getElementById("gasto-fecha").value
    };

    try {
        const res = await fetch(`${API_URL}/gastos`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });

        if (!res.ok) {
            const err = await res.json();
            alert(`Error registrando gasto: ${err.message}`);
            return;
        }

        e.target.reset();
        alert("Gasto registrado correctamente.");
    } catch (error) {
        console.error("Error guardando gasto:", error);
    }
});

async function filtrarGastos() {
    const inicio = document.getElementById("filtro-gasto-inicio").value;
    const fin = document.getElementById("filtro-gasto-fin").value;

    if (!inicio || !fin) {
        alert("Seleccione fecha de inicio y fecha de fin.");
        return;
    }

    try {
        const res = await fetch(`${API_URL}/gastos/filtrar?inicio=${inicio}&fin=${fin}`);
        if (!res.ok) return;
        const gastos = await res.json();

        const contenedor = document.getElementById("lista-gastos");
        contenedor.innerHTML = "";

        if (gastos.length === 0) {
            contenedor.innerHTML = "<p>No se encontraron gastos en ese rango de fechas.</p>";
            return;
        }

        gastos.forEach(g => {
            contenedor.innerHTML += `
                <div class="card">
                    <h3>$${g.valor}</h3>
                    <p><strong>Concepto:</strong> ${g.descripcion}</p>
                    <p><strong>Fecha:</strong> ${g.fechaGasto}</p>
                    <p><strong>Comprobante:</strong> ${g.serialComprobante || "N/A"}</p>
                </div>`;
        });
    } catch (error) {
        console.error("Error filtrando gastos:", error);
    }
}

// ==========================================
// 5. NAVEGACIÓN, CALENDARIO Y MODALES
// ==========================================
function mostrarSeccion(seccion, botonClick) {
    document.querySelectorAll(".nav-btn").forEach(btn => btn.classList.remove("active"));
    botonClick.classList.add("active");

    document.getElementById("sec-cerdas").classList.toggle("hidden", seccion !== "cerdas");
    document.getElementById("sec-inventario").classList.toggle("hidden", seccion !== "inventario");
    document.getElementById("sec-gastos").classList.toggle("hidden", seccion !== "gastos");
    document.getElementById("sec-calendario").classList.toggle("hidden", seccion !== "calendario");

    const titulos = {
        cerdas: "Control de Cerdas y Bandas",
        inventario: "Inventario y Simulador de Consumo",
        gastos: "Control de Gastos Operativos",
        calendario: "Calendario y Alertas Biológicas"
    };
    document.getElementById("titulo-seccion").textContent = titulos[seccion];
    document.getElementById("btn-accion-principal").classList.toggle("hidden", seccion !== "cerdas");

    if (seccion === "inventario") cargarInventario();
    if (seccion === "calendario") cargarCalendario();
}

async function cargarCalendario() {
    try {
        const seleccionadas = Array.from(document.querySelectorAll(".chk-banda:checked")).map(chk => chk.value);
        const query = seleccionadas.length > 0 ? `?bandas=${seleccionadas.join(",")}` : "";

        const res = await fetch(`${API_URL}/calendario${query}`);
        if (!res.ok) return;
        const eventos = await res.json();

        const contenedor = document.getElementById("lista-calendario");
        contenedor.innerHTML = "";

        if (eventos.length === 0) {
            contenedor.innerHTML = "<p>No hay eventos programados en el calendario.</p>";
            return;
        }

        eventos.forEach(ev => {
            contenedor.innerHTML += `
                <div class="card">
                    <span class="badge">${ev.fecha}</span>
                    <h3 style="margin-top:0.5rem;">${ev.tipoEvento}</h3>
                    <p>${ev.descripcion}</p>
                    <p><strong>Banda:</strong> ${ev.nombreBanda}</p>
                </div>`;
        });
    } catch (error) {
        console.error("Error cargando calendario:", error);
    }
}

function abrirModalNuevaCerda() { document.getElementById("modal-cerda").classList.remove("hidden"); }
function cerrarModal() { document.getElementById("modal-cerda").classList.add("hidden"); }