// ==========================================
// EDITAR CERDA: datos y estado, inseminaciones y partos.
// Usa lo que ya define app.js (API_URL, esc, extraerMensajeError, cargarCerdas...).
// ==========================================
(function () {
    const ESTADOS = [
        ["VACIA", "Vacía"], ["CON_PRODUCTO", "Con producto"], ["EN_CALOR", "En calor"],
        ["INSEMINADA", "Inseminada"], ["GESTACION", "Gestación"], ["LACTANCIA", "Lactancia"]
    ];

    const panel = document.getElementById("edicion-panel");
    const botonesPestana = document.querySelectorAll(".edicion-pestanas button");
    let datos = null;          // última respuesta del servidor
    let pestana = "datos";
    let editandoId = null;     // null = formulario cerrado, 0 = registro nuevo, otro = id que se edita
    let ocupado = false;       // evita guardar dos veces con doble clic

    window.abrirEdicionCerda = async function (serial) {
        const res = await fetch(url(serial));
        if (!res.ok) {
            notificar(`Error: ${await extraerMensajeError(res)}`);
            return;
        }
        datos = await res.json();
        actualizarDatalistsGlobales();
        cambiarPestana("datos");
        document.getElementById("modal-edicion").classList.remove("hidden");
    };

    botonesPestana.forEach(b => b.addEventListener("click", () => cambiarPestana(b.dataset.pestana)));

    function cambiarPestana(nueva) {
        pestana = nueva;
        editandoId = null;
        dibujar();
    }

    function url(serial, ruta = "") {
        return `${API_URL}/cerdas/${encodeURIComponent(serial)}/edicion${ruta}`;
    }

    /** Envía el cambio y redibuja con lo que respondió el servidor. */
    async function enviar(metodo, ruta, cuerpo, mensajeExito) {
        if (ocupado) return;
        ocupado = true;
        try {
            const res = await fetch(url(datos.cerda.serial, ruta), {
                method: metodo,
                headers: { "Content-Type": "application/json" },
                body: cuerpo ? JSON.stringify(cuerpo) : undefined
            });
            if (!res.ok) {
                notificar(await extraerMensajeError(res), "error");
                return;
            }
            datos = await res.json();
            editandoId = null;
            notificar(`✅ ${mensajeExito}`);
            await cargarLotesSilencioso();
            await cargarCerdas();
            dibujar();
        } catch {
            notificar("No se pudo guardar. Revisa la conexión a internet.", "error");
        } finally {
            ocupado = false;
        }
    }

    // ---------- Piezas de formulario ----------
    function campo(etiqueta, nombre, valor, atributos = "") {
        return `<label class="edicion-campo">${etiqueta}<input name="${nombre}" value="${esc(valor)}" ${atributos}></label>`;
    }
    function lista(etiqueta, nombre, opciones, elegido) {
        return `<label class="edicion-campo">${etiqueta}<select name="${nombre}">${opciones.map(([v, t]) =>
            `<option value="${esc(v)}" ${String(v) === String(elegido ?? "") ? "selected" : ""}>${esc(t)}</option>`).join("")}</select></label>`;
    }
    function numeroONull(texto) {
        return texto === "" ? null : Number(texto);
    }

    // ---------- Dibujar ----------
    function dibujar() {
        document.getElementById("edicion-titulo").textContent = `✏️ Editar ${datos.cerda.serial}`;
        botonesPestana.forEach(b => b.setAttribute("aria-selected", String(b.dataset.pestana === pestana)));
        if (pestana === "datos") dibujarDatos();
        else if (pestana === "inseminaciones") dibujarInseminaciones();
        else if (pestana === "partos") dibujarPartos();
        else dibujarDestetes();
    }

    function dibujarDatos() {
        const c = datos.cerda;
        const bandas = [["", "Sin banda"], ...bandasGlobales.map(b => [b.id, b.nombreBanda])];
        if (c.bandaId && !bandas.some(([id]) => id === c.bandaId)) bandas.push([c.bandaId, c.nombreBanda]); // banda antigua
        panel.innerHTML = `
            <form>
                <div class="edicion-dos">
                    ${campo("Serial", "serial", c.serial, 'required maxlength="50"')}
                    ${campo("Ubicación", "ubicacion", c.ubicacion, 'required list="dl-jaulas-con-parideras" autocomplete="off"')}
                </div>
                <div class="edicion-dos">
                    ${lista("Banda", "bandaId", bandas, c.bandaId)}
                    ${lista("Estado", "estado", ESTADOS, c.estado)}
                </div>
                ${campo("Partos antes de entrar al sistema", "partosPrevios", c.partosPrevios, 'type="number" min="0" max="30" step="1" required')}
                <div data-solo="CON_PRODUCTO"><div class="edicion-dos">
                    ${campo("Empezó el producto", "fechaInicioProducto", c.fechaInicioProducto || fechaDeHoy(), `type="date" max="${fechaDeHoy()}"`)}
                    ${campo("Se quita el producto", "fechaFinProducto", c.fechaFinProducto || "", 'type="date"')}
                </div></div>
                <div data-solo="EN_CALOR">${campo("Fecha en que entró en calor", "fechaInicioCalor", c.fechaInicioCalor || fechaDeHoy(), `type="date" max="${fechaDeHoy()}"`)}</div>
                <div data-solo="GESTACION">${lista("Recelos validados", "recelosValidados", [[1, "1 recelo, día 19"], [2, "2 recelos, día 39"]], c.recelosValidados || 1)}</div>
                <p class="edicion-nota" id="edicion-nota-estado"></p>
                ${lista("Calidad maternal", "calidad", [["BUENA", "Buena"], ["BAJA_CALIDAD", "Baja calidad"]], c.calidad || "BUENA")}
                <div id="edicion-motivo">${campo("Motivo de la baja calidad", "motivoBajaCalidad", c.motivoBajaCalidad || "", 'maxlength="255"')}</div>
                <button type="submit" class="btn-primary">Guardar datos</button>
            </form>`;

        const form = panel.querySelector("form");
        const ajustar = () => {
            const estado = form.estado.value;
            form.querySelectorAll("[data-solo]").forEach(d => d.classList.toggle("hidden", d.dataset.solo !== estado));
            document.getElementById("edicion-motivo").classList.toggle("hidden", form.calidad.value !== "BAJA_CALIDAD");
            const estabaPrenada = c.estado === "INSEMINADA" || c.estado === "GESTACION";
            const sinPrenez = ["VACIA", "CON_PRODUCTO", "EN_CALOR"].includes(estado);
            document.getElementById("edicion-nota-estado").textContent =
                c.estado === "LACTANCIA" && estado !== "LACTANCIA" ? "Para destetar usa el botón Destetar y Pesar de la tarjeta. Aquí el cambio queda sin pesos ni estadística."
                : estabaPrenada && sinPrenez ? "Al guardar, la inseminación actual quedará como \"No quedó preñada\"."
                : estado !== c.estado && (estado === "INSEMINADA" || estado === "GESTACION") ? "Se usará la inseminación más reciente. Si falta, agrégala primero en Inseminaciones."
                : estado !== c.estado && estado === "LACTANCIA" ? "Se usará el parto más reciente. Si falta, agrégalo primero en Partos."
                : "";
        };
        form.addEventListener("change", ajustar);
        ajustar();

        form.addEventListener("submit", (e) => {
            e.preventDefault();
            let ubicacion = form.ubicacion.value.trim();
            if (/^\d+$/.test(ubicacion)) ubicacion = `JAULA ${ubicacion}`; // igual que al registrar
            enviar("PUT", "", {
                serial: form.serial.value.trim(),
                ubicacion,
                bandaId: Number(form.bandaId.value) || null,
                partosPrevios: Number(form.partosPrevios.value),
                estado: form.estado.value,
                fechaInicioProducto: form.fechaInicioProducto.value || null,
                fechaFinProducto: form.fechaFinProducto.value || null,
                fechaInicioCalor: form.fechaInicioCalor.value || null,
                recelosValidados: Number(form.recelosValidados.value),
                calidad: form.calidad.value,
                motivoBajaCalidad: form.motivoBajaCalidad.value.trim()
            }, "Cambios guardados.");
        });
    }

    /** Lista de registros con sus botones, más el formulario de agregar o editar si está abierto. */
    function dibujarHistorial({ filas, vacio, textoAgregar, formulario }) {
        panel.innerHTML = `
            ${filas.length === 0 ? `<p class="edicion-nota">${vacio}</p>` : filas.map(f => `
                <div class="edicion-fila">
                    <div><strong>${esc(f.titulo)}</strong><p>${esc(f.detalle)}</p></div>
                    <div class="edicion-fila-botones">
                        <button type="button" class="btn-accion btn-edit-icon" data-editar="${f.id}">Editar</button>
                        <button type="button" class="btn-accion btn-delete-icon" data-borrar="${f.id}">Borrar</button>
                    </div>
                </div>`).join("")}
            ${editandoId === null ? (textoAgregar
                ? `<button type="button" class="btn-primary edicion-agregar" data-editar="0">${textoAgregar}</button>` : "")
                : `<form class="edicion-form">${formulario}
                       <div class="modal-actions">
                           <button type="button" class="btn-secondary" data-cancelar>Cancelar</button>
                           <button type="submit" class="btn-primary">${editandoId === 0 ? "Agregar" : "Guardar cambios"}</button>
                       </div>
                   </form>`}`;

        panel.querySelectorAll("[data-editar]").forEach(b => b.addEventListener("click", () => {
            editandoId = Number(b.dataset.editar);
            dibujar();
            panel.querySelector("form").scrollIntoView({ block: "nearest" });
        }));
        panel.querySelector("[data-cancelar]")?.addEventListener("click", () => { editandoId = null; dibujar(); });
        return panel.querySelector("form");
    }

    /** Al escribir la fecha, marca la casilla solo si el registro es el más reciente de la cerda. */
    function conectarCasillaActual(form, nombreFecha, puedeSerActual) {
        const casilla = form.dejarComoActual;
        if (!casilla) return;
        const ajustar = () => {
            const posible = form[nombreFecha].value !== "" && puedeSerActual(form[nombreFecha].value);
            casilla.checked = posible;
            casilla.disabled = !posible;
        };
        form[nombreFecha].addEventListener("change", ajustar);
        ajustar();
    }

    function dibujarInseminaciones() {
        const lista_ = datos.inseminaciones;
        const partos = datos.partos;
        const i = lista_.find(x => x.id === editandoId) || {};
        const resultado = x => x.exitoso === false ? "No quedó preñada"
            : partos.some(p => p.fechaPartoReal >= x.fechaInseminacion) ? "Parió"
            : x.exitoso ? "Quedó preñada" : "En curso";

        const semenes = [["337", "Semen 337"], ["Materno", "Semen Materno"]];
        if (i.tipoSemen && !semenes.some(([v]) => v === i.tipoSemen)) semenes.push([i.tipoSemen, i.tipoSemen]);

        const form = dibujarHistorial({
            filas: lista_.map(x => ({
                id: x.id, titulo: x.fechaInseminacion,
                detalle: `${x.horario} · ${x.tipoSemen} · ${x.encargado} · ${resultado(x)}`
            })),
            vacio: "Esta cerda no tiene inseminaciones registradas.",
            textoAgregar: "Agregar inseminación",
            formulario: `
                <div class="edicion-dos">
                    ${campo("Fecha", "fechaInseminacion", i.fechaInseminacion || fechaDeHoy(), `type="date" max="${fechaDeHoy()}" required`)}
                    ${lista("Jornada", "horario", [["MAÑANA", "Mañana"], ["TARDE", "Tarde"]], i.horario)}
                </div>
                <div class="edicion-dos">
                    ${campo("Trabajador responsable", "encargado", i.encargado || "", "required")}
                    ${lista("Semen", "tipoSemen", semenes, i.tipoSemen)}
                </div>
                <div class="edicion-dos">
                    ${campo("Costo en pesos, opcional", "costoInseminacion", i.costoInseminacion ?? "", 'type="number" min="0" step="any"')}
                    ${lista("Resultado", "exitoso", [["", "En curso"], ["true", "Quedó preñada"], ["false", "No quedó preñada"]], i.exitoso)}
                </div>
                ${campo("Observación, opcional", "observaciones", i.observaciones || "")}
                ${editandoId === 0 ? `<label class="edicion-casilla"><input type="checkbox" name="dejarComoActual">
                    <span>Es la inseminación actual. La cerda pasa a <strong>INSEMINADA</strong>.</span></label>` : ""}`
        });

        if (form) {
            conectarCasillaActual(form, "fechaInseminacion", fecha =>
                lista_.every(x => x.fechaInseminacion <= fecha) && partos.every(p => p.fechaPartoReal < fecha));
            form.addEventListener("submit", (e) => {
                e.preventDefault();
                const id = editandoId;
                enviar(id === 0 ? "POST" : "PUT", id === 0 ? "/inseminaciones" : `/inseminaciones/${id}`, {
                    fechaInseminacion: form.fechaInseminacion.value,
                    horario: form.horario.value,
                    encargado: form.encargado.value.trim(),
                    tipoSemen: form.tipoSemen.value,
                    costoInseminacion: numeroONull(form.costoInseminacion.value),
                    observaciones: form.observaciones.value.trim(),
                    exitoso: form.exitoso.value === "" ? null : form.exitoso.value === "true",
                    dejarComoActual: form.dejarComoActual?.checked || false
                }, id === 0 ? "Inseminación agregada." : "Inseminación corregida.");
            });
        }
        conectarBorrado("/inseminaciones", "Borrar inseminación", "Inseminación borrada.", id =>
            `Se borrará la inseminación del ${lista_.find(x => x.id === id).fechaInseminacion}.`
            + (["INSEMINADA", "GESTACION"].includes(datos.cerda.estado) && lista_[0].id === id
                ? " Si no hay otra que la tenga preñada, la cerda quedará VACÍA." : "") + ` No se puede deshacer.`);
    }

    function dibujarPartos() {
        const partos = datos.partos;
        const p = partos.find(x => x.id === editandoId) || {};
        const cantidad = (etiqueta, nombre) =>
            campo(etiqueta, nombre, p[nombre] ?? (nombre === "nacidosVivos" ? "" : 0), 'type="number" min="0" max="30" step="1" required');

        const form = dibujarHistorial({
            filas: partos.map(x => ({
                id: x.id, titulo: x.fechaPartoReal,
                detalle: `${x.nacidosVivos} vivos · ${x.nacidosMuertos} muertos · ${x.sacrificados} sacrificados · ${x.momias} momias`
                    + (x.serialLote ? ` · ${x.serialLote}` : "")
            })),
            vacio: "Esta cerda no tiene partos registrados.",
            textoAgregar: "Agregar parto",
            formulario: `
                ${campo("Fecha del parto", "fechaPartoReal", p.fechaPartoReal || fechaDeHoy(), `type="date" max="${fechaDeHoy()}" required`)}
                <div class="edicion-dos">${cantidad("Nacidos vivos", "nacidosVivos")}${cantidad("Nacidos muertos", "nacidosMuertos")}</div>
                <div class="edicion-dos">${cantidad("Sacrificados", "sacrificados")}${cantidad("Momias", "momias")}</div>
                ${campo("Peso promedio al nacer en gramos, opcional", "pesoPromedioNacimiento", p.pesoPromedioNacimiento > 0 ? p.pesoPromedioNacimiento : "", 'type="number" min="0" step="any"')}
                ${campo("Observación, opcional", "observaciones", p.observaciones || "")}
                ${p.serialLote ? `<p class="edicion-nota">Si cambias los nacidos vivos, ${esc(p.serialLote)} se ajusta igual.</p>` : ""}
                ${editandoId === 0 ? `<label class="edicion-casilla"><input type="checkbox" name="dejarComoActual">
                    <span>Es el parto actual. La cerda pasa a <strong>LACTANCIA</strong> y los vivos se suman al lote de su banda.</span></label>` : ""}`
        });

        if (form) {
            conectarCasillaActual(form, "fechaPartoReal", fecha =>
                partos.every(x => x.fechaPartoReal < fecha) && datos.inseminaciones.every(i => i.fechaInseminacion <= fecha));
            form.addEventListener("submit", (e) => {
                e.preventDefault();
                const id = editandoId;
                enviar(id === 0 ? "POST" : "PUT", id === 0 ? "/partos" : `/partos/${id}`, {
                    fechaPartoReal: form.fechaPartoReal.value,
                    nacidosVivos: Number(form.nacidosVivos.value),
                    nacidosMuertos: Number(form.nacidosMuertos.value),
                    sacrificados: Number(form.sacrificados.value),
                    momias: Number(form.momias.value),
                    pesoPromedioNacimiento: numeroONull(form.pesoPromedioNacimiento.value),
                    observaciones: form.observaciones.value.trim(),
                    dejarComoActual: form.dejarComoActual?.checked || false
                }, id === 0 ? "Parto agregado." : "Parto corregido.");
            });
        }
        conectarBorrado("/partos", "Borrar parto", "Parto borrado.", id => {
            const x = partos.find(y => y.id === id);
            return `Se borrará el parto del ${x.fechaPartoReal}.`
                + (datos.cerda.estado === "LACTANCIA" && partos[0].id === id
                    ? " La cerda volverá a GESTACIÓN, o a VACÍA si no tiene inseminación." : "")
                + (x.serialLote ? ` Sus lechones también saldrán de ${x.serialLote}.` : "") + " No se puede deshacer.";
        });
    }

    // Los destetes se crean desde la tarjeta, porque hay que pesar cada cerdo. Aquí se corrigen o se deshacen.
    function dibujarDestetes() {
        const destetes = datos.destetes;
        const d = destetes.find(x => x.id === editandoId) || {};
        const form = dibujarHistorial({
            filas: destetes.map(x => ({
                id: x.id, titulo: x.fechaDestete,
                detalle: `${x.totalDestetados} destetados · ${x.diasLactancia} días · ${enKilos(x.pesoTotal)}`
                    + (x.observaciones ? ` · ${x.observaciones}` : "")
            })),
            vacio: "Esta cerda no tiene destetes. Se registran con el botón Destetar y Pesar cuando está en lactancia.",
            textoAgregar: null,
            formulario: `
                ${campo("Fecha del destete", "fechaDestete", d.fechaDestete, `type="date" max="${fechaDeHoy()}" required`)}
                ${campo("Observación, opcional", "observaciones", d.observaciones || "")}
                <p class="edicion-nota">Para corregir un peso, borra el destete y vuelve a pesar.</p>`
        });
        form?.addEventListener("submit", (e) => {
            e.preventDefault();
            enviar("PUT", `/destetes/${editandoId}`, {
                fechaDestete: form.fechaDestete.value, observaciones: form.observaciones.value.trim()
            }, "Destete corregido.");
        });
        conectarBorrado("/destetes", "Deshacer destete", "Destete borrado. La cerda volvió a lactancia.", () =>
            "La cerda volverá a LACTANCIA con sus cerdos y su banda, y se borrarán los pesos de este destete.");
    }

    function conectarBorrado(ruta, titulo, mensajeExito, describir) {
        panel.querySelectorAll("[data-borrar]").forEach(b => b.addEventListener("click", async () => {
            const id = Number(b.dataset.borrar);
            const seguro = await confirmar({ titulo, mensaje: describir(id), textoAceptar: "Borrar", peligro: true });
            if (seguro) enviar("DELETE", `${ruta}/${id}`, null, mensajeExito);
        }));
    }
})();
