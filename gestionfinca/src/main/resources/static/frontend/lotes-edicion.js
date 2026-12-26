// ==========================================
// EDITAR Y ELIMINAR LOTES
// Para editar se escoge la cerda y salen solo los cerdos que ella parió.
// Usa lo que ya definen app.js y lechones.js.
// ==========================================
(function () {
    const form = document.getElementById("form-editar-lote");
    const selCerda = document.getElementById("el-cerda");
    const caja = document.getElementById("el-cerdos");
    const SIN_MADRE = "Sin madre registrada";
    const madreDe = l => l.serialMadre || SIN_MADRE;

    let lote = null;
    let lechones = [];
    let cerdaMostrada = "";
    let sinGuardar = false;

    window.abrirEdicionLote = async function (loteId) {
        const datos = await pedirJson(`/lotes/${loteId}/edicion`);
        if (!datos) return;
        lote = lotesGlobales.find(l => l.id === loteId);
        lechones = datos;
        actualizarDatalistsGlobales();

        document.getElementById("el-lote").textContent = lote.serialLote;
        document.getElementById("el-ubicacion").value = lote.ubicacion;
        const madres = [...new Set(lechones.map(madreDe))].sort();
        selCerda.innerHTML = '<option value="">Escoge la cerda...</option>' + madres.map(m =>
            `<option value="${esc(m)}">${esc(m)} · ${lechones.filter(l => madreDe(l) === m).length} cerdos</option>`).join("");
        mostrarCerda("");
        document.getElementById("modal-editar-lote").classList.remove("hidden");
    };

    function mostrarCerda(cerda) {
        cerdaMostrada = cerda;
        selCerda.value = cerda;
        sinGuardar = false;
        document.getElementById("el-nota").textContent = cerda
            ? "Quitar es para un cerdo que se registró por error: también se descuenta del parto. Si murió, cámbiale el estado."
            : "Escoge una cerda para ver y corregir los cerdos de su parto.";

        const delParto = cerda ? lechones.filter(l => madreDe(l) === cerda) : [];
        document.getElementById("el-titulo-lista").classList.toggle("hidden", !cerda);
        document.getElementById("el-conteo").textContent =
            delParto.length === 1 ? "1 cerdo" : `${delParto.length} cerdos`;

        if (!cerda) {
            caja.innerHTML = `<p class="panel-vacio"><span class="panel-vacio-icono">🐖</span>
                Arriba, escoge la cerda que parió para ver sus cerdos.</p>`;
            return;
        }

        caja.innerHTML = delParto.map(l => {
            const opcion = (v, t, actual) => `<option value="${v}" ${v === actual ? "selected" : ""}>${t}</option>`;
            const estados = [["VIVO", "Vivo"], ...Object.entries(CAUSAS_MUERTE).map(([v, t]) => [v, `Murió: ${t.toLowerCase()}`])];
            if (l.estado === "SIN_CAUSA") estados.push(["SIN_CAUSA", "Murió, sin causa"]);
            const generos = [["MACHO", "Macho"], ["HEMBRA", "Hembra"]];
            if (l.genero === "SIN_DATO") generos.unshift(["SIN_DATO", "Sin dato"]);
            const conOtra = l.serialActual && l.serialActual !== l.serialMadre
                ? `<span class="cerdo-cria">lo cría ${esc(l.serialActual)}</span>` : "";
            return `
                <div class="fila-cerdo ${l.estado === "VIVO" ? "" : "muerto"}" data-id="${l.id}">
                    <div class="fila-cerdo-titulo">
                        <span class="fila-cerdo-nombre"><span class="cerdo-numero">${l.numero || l.id}</span>${conOtra}</span>
                        <button type="button" class="btn-quitar" data-quitar>Quitar</button>
                    </div>
                    <div class="fila-cerdo-campos">
                        <label class="edicion-campo">Sexo<select name="genero">${generos.map(([v, t]) => opcion(v, t, l.genero)).join("")}</select></label>
                        <label class="edicion-campo">Al nacer, gramos<input name="nacer" type="number" min="0" step="any" value="${l.pesoNacimiento ?? ""}" placeholder="Sin pesar"></label>
                        ${l.destetado ? `<label class="edicion-campo">Al destete, kilos<input name="destete" type="number" min="0.5" max="40" step="any" value="${l.pesoDestete / 1000}" required></label>` : ""}
                        <label class="edicion-campo">Estado<select name="estado">${estados.map(([v, t]) => opcion(v, t, l.estado)).join("")}</select></label>
                    </div>
                </div>`;
        }).join("");
    }

    async function puedeDescartar() {
        return !sinGuardar || confirmar({
            titulo: "Hay cambios sin guardar",
            mensaje: `Los cambios en los cerdos de ${cerdaMostrada} se van a perder.`,
            textoAceptar: "Descartar", textoCancelar: "Seguir editando", peligro: true
        });
    }

    selCerda.addEventListener("change", async () => {
        const nueva = selCerda.value;
        if (await puedeDescartar()) mostrarCerda(nueva);
        else selCerda.value = cerdaMostrada;
    });
    const cerrar = async () => { if (await puedeDescartar()) cerrarModal("modal-editar-lote"); };
    document.getElementById("el-cancelar").addEventListener("click", cerrar);
    document.getElementById("el-cerrar").addEventListener("click", cerrar);
    caja.addEventListener("input", () => { sinGuardar = true; });
    caja.addEventListener("change", (e) => {
        if (e.target.name !== "estado") return; // el color avisa cuáles quedaron como muertos
        e.target.closest(".fila-cerdo").classList.toggle("muerto", e.target.value !== "VIVO");
    });
    caja.addEventListener("click", (e) => {
        const boton = e.target.closest("[data-quitar]");
        if (!boton) return;
        const fila = boton.closest(".fila-cerdo");
        const quitado = fila.classList.toggle("quitado");
        fila.querySelectorAll("input, select").forEach(c => { c.disabled = quitado; }); // un campo oculto no debe frenar el guardado
        boton.textContent = quitado ? "Deshacer" : "Quitar";
        sinGuardar = true;
    });

    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        const textoUbicacion = document.getElementById("el-ubicacion").value.trim();
        let ubicacion = null;
        if (textoUbicacion.toUpperCase() !== lote.ubicacion.toUpperCase()) {
            ubicacion = normalizarYValidarJaula(textoUbicacion, true);
            if (!ubicacion) return;
        }

        const filas = [...caja.querySelectorAll(".fila-cerdo")];
        const eliminados = filas.filter(f => f.classList.contains("quitado")).map(f => Number(f.dataset.id));
        if (eliminados.length > 0) {
            const seguro = await confirmar({
                titulo: eliminados.length === 1 ? "Quitar 1 cerdo" : `Quitar ${eliminados.length} cerdos`,
                mensaje: `Se borran del lote y se descuentan de los nacidos vivos de ${cerdaMostrada}. No se puede deshacer.`,
                textoAceptar: "Quitar y guardar", peligro: true
            });
            if (!seguro) return;
        }

        if (filas.length > 0) {
            const valor = (f, nombre) => f.querySelector(`[name=${nombre}]`)?.value;
            const guardado = await enviarJson("PUT", `/lotes/${lote.id}/edicion`, {
                lechones: filas.filter(f => !f.classList.contains("quitado")).map(f => ({
                    id: Number(f.dataset.id),
                    genero: valor(f, "genero"),
                    pesoNacimiento: valor(f, "nacer") === "" ? null : Number(valor(f, "nacer")),
                    pesoDestete: valor(f, "destete") ? Math.round(Number(valor(f, "destete")) * 1000) : null,
                    estado: valor(f, "estado")
                })),
                eliminados
            }, form);
            if (!guardado) return;
            sinGuardar = false;
        }
        if (ubicacion && !await enviarJson("PUT", `/lotes/${lote.id}/asignar-corral?corral=${encodeURIComponent(ubicacion)}`, {}, form)) return;

        cerrarModal("modal-editar-lote");
        await cargarLotes();
        notificar(`✅ ${lote.serialLote} actualizado.`);
    });

    // ---------- Eliminar y papelera ----------
    async function accion(metodo, ruta) {
        const res = await fetch(`${API_URL}${ruta}`, { method: metodo });
        if (!res.ok) notificar(await extraerMensajeError(res), "error");
        return res.ok;
    }

    window.eliminarLote = async function (loteId) {
        const l = lotesGlobales.find(x => x.id === loteId);
        const datos = await pedirJson(`/lotes/${loteId}/lechones`);
        if (!datos) return;
        const enLactancia = new Set(cerdasGlobales.filter(c => c.estado === "LACTANCIA").map(c => c.serial));
        const criando = [...new Set(datos.filter(x => !x.destetado).map(x => x.serialActual))].filter(s => enLactancia.has(s));

        const seguro = await confirmar({
            titulo: `¿Enviar ${l.serialLote} a la papelera?`,
            mensaje: `Tiene ${l.cantidadCerdosActual} cerdos vivos. Podrás restaurarlo desde la Papelera.`
                + (criando.length ? `\n\nOjo: ${criando.join(", ")} ${criando.length === 1 ? "todavía cría" : "todavía crían"} cerdos de este lote. Mientras esté en la papelera no saldrán para pesar en el destete.` : ""),
            textoAceptar: "Enviar a la papelera", peligro: true
        });
        if (!seguro || !await accion("DELETE", `/lotes/${loteId}`)) return;
        await cargarLotes();
        notificar(`✅ ${l.serialLote} está en la papelera.`);
    };

    window.cargarPapeleraLotes = async function () {
        const lotes = await pedirJson("/lotes/papelera");
        if (!lotes) return;
        const contenedor = document.getElementById("lista-papelera-lotes");
        contenedor.innerHTML = lotes.length === 0 ? "<p>No hay lotes en la papelera.</p>" : lotes.map(l => `
            <div class="card" style="border-left-color: var(--danger);">
                <h3>${esc(l.serialLote)}</h3>
                <p><strong>Banda:</strong> ${esc(l.nombreBanda)} · <strong>Cerdos vivos:</strong> ${l.cantidadCerdosActual}</p>
                <p><strong>Enviado a la papelera:</strong> ${esc(l.fechaEliminacion)}</p>
                <button class="btn-primary" style="width:100%; margin-top:0.5rem;" data-restaurar="${l.id}">↩️ Restaurar</button>
                <button class="btn-danger" data-borrar="${l.id}">🗑️ Borrar, sin deshacer</button>
            </div>`).join("");

        contenedor.querySelectorAll("[data-restaurar]").forEach(b => b.addEventListener("click", async () => {
            if (!await accion("PUT", `/lotes/${b.dataset.restaurar}/restaurar`)) return;
            await cargarLotesSilencioso();
            await cargarPapeleraLotes();
            notificar("✅ Lote restaurado.");
        }));
        contenedor.querySelectorAll("[data-borrar]").forEach(b => b.addEventListener("click", async () => {
            const l = lotes.find(x => x.id === Number(b.dataset.borrar));
            const texto = await pedirTexto({
                titulo: "Borrar definitivamente",
                mensaje: `Se borran ${l.serialLote} y todos sus cerdos, también de las muertes que cuentan para las madres.\nLos partos y destetes quedan en la historia de cada cerda.\n\nPara confirmar, escribe: ${l.serialLote}`,
                placeholder: l.serialLote, textoAceptar: "Borrar para siempre", peligro: true, exigirTexto: l.serialLote
            });
            if (!texto || !await accion("DELETE", `/lotes/${l.id}/definitivo`)) return;
            await cargarPapeleraLotes();
            notificar(`✅ ${l.serialLote} borrado.`);
        }));
    };
})();
