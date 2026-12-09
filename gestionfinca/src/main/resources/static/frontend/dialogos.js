// ==========================================
// DIÁLOGOS PROPIOS DE LA APLICACIÓN
// Reemplazan las ventanas del navegador (alert, confirm, prompt), que se ven
// distintas en cada navegador, no se pueden diseñar y bloquean toda la página.
//
//   notificar("✅ Guardado")                 -> aviso en la esquina que se cierra solo
//   await confirmar({ titulo, mensaje })     -> cuadro con Aceptar / Cancelar (true/false)
//   await pedirTexto({ titulo, mensaje })    -> cuadro con un campo de texto (texto o null)
// ==========================================

(function () {
    const ICONOS = { exito: "✅", error: "⛔", aviso: "⚠️", info: "ℹ️" };

    function crearContenedorAvisos() {
        let contenedor = document.getElementById("contenedor-avisos");
        if (!contenedor) {
            contenedor = document.createElement("div");
            contenedor.id = "contenedor-avisos";
            contenedor.setAttribute("aria-live", "polite");
            document.body.appendChild(contenedor);
        }
        return contenedor;
    }

    // Decide el color según cómo empieza el mensaje, para no tener que cambiar cada llamada.
    function detectarTipo(texto) {
        if (texto.startsWith("✅")) return "exito";
        if (texto.startsWith("⚠️")) return "aviso";
        if (texto.startsWith("⛔") || /^(error|no se)/i.test(texto)) return "error";
        return "info";
    }

    function quitarIconoInicial(texto) {
        return texto.replace(/^(✅|⚠️|⛔|❌|ℹ️)\s*/u, "");
    }

    /** Aviso no bloqueante en la esquina. Los errores duran más y se cierran con un clic. */
    window.notificar = function (mensaje, tipo) {
        const texto = String(mensaje ?? "");
        const tipoFinal = tipo || detectarTipo(texto);
        const duracion = tipoFinal === "error" || tipoFinal === "aviso" ? 7000 : 3500;

        const aviso = document.createElement("div");
        aviso.className = `aviso aviso-${tipoFinal}`;
        aviso.setAttribute("role", tipoFinal === "error" ? "alert" : "status");

        const icono = document.createElement("span");
        icono.className = "aviso-icono";
        icono.textContent = ICONOS[tipoFinal];

        const cuerpo = document.createElement("div");
        cuerpo.className = "aviso-texto";
        cuerpo.textContent = quitarIconoInicial(texto); // textContent: nunca interpreta HTML

        const cerrar = document.createElement("button");
        cerrar.className = "aviso-cerrar";
        cerrar.type = "button";
        cerrar.setAttribute("aria-label", "Cerrar aviso");
        cerrar.textContent = "×";

        aviso.append(icono, cuerpo, cerrar);
        crearContenedorAvisos().appendChild(aviso);
        requestAnimationFrame(() => aviso.classList.add("visible"));

        let temporizador = setTimeout(quitar, duracion);
        function quitar() {
            clearTimeout(temporizador);
            aviso.classList.remove("visible");
            setTimeout(() => aviso.remove(), 250);
        }
        cerrar.addEventListener("click", quitar);
        // Mientras el mouse está encima, no desaparece (para alcanzar a leerlo).
        aviso.addEventListener("mouseenter", () => clearTimeout(temporizador));
        aviso.addEventListener("mouseleave", () => { temporizador = setTimeout(quitar, 2500); });
    };

    /**
     * Cuadro de diálogo genérico. Devuelve una promesa con el resultado.
     * opciones: titulo, mensaje, textoAceptar, textoCancelar, peligro, conCampo, placeholder, valorInicial, exigirTexto
     */
    function abrirDialogo(opciones) {
        return new Promise((resolver) => {
            const anteriorFoco = document.activeElement;

            const fondo = document.createElement("div");
            fondo.className = "dialogo-fondo";

            const caja = document.createElement("div");
            caja.className = "dialogo" + (opciones.peligro ? " dialogo-peligro" : "");
            caja.setAttribute("role", "dialog");
            caja.setAttribute("aria-modal", "true");

            const titulo = document.createElement("h3");
            titulo.className = "dialogo-titulo";
            titulo.textContent = opciones.titulo || "Confirmar";
            caja.appendChild(titulo);

            if (opciones.mensaje) {
                const mensaje = document.createElement("p");
                mensaje.className = "dialogo-mensaje";
                mensaje.textContent = opciones.mensaje;
                caja.appendChild(mensaje);
            }

            let campo = null;
            if (opciones.conCampo) {
                campo = document.createElement("input");
                campo.type = "text";
                campo.className = "dialogo-campo";
                campo.placeholder = opciones.placeholder || "";
                campo.value = opciones.valorInicial || "";
                campo.autocomplete = "off";
                caja.appendChild(campo);
            }

            const acciones = document.createElement("div");
            acciones.className = "dialogo-acciones";
            const botonCancelar = document.createElement("button");
            botonCancelar.type = "button";
            botonCancelar.className = "dialogo-btn dialogo-btn-cancelar";
            botonCancelar.textContent = opciones.textoCancelar || "Cancelar";
            const botonAceptar = document.createElement("button");
            botonAceptar.type = "button";
            botonAceptar.className = "dialogo-btn " + (opciones.peligro ? "dialogo-btn-peligro" : "dialogo-btn-aceptar");
            botonAceptar.textContent = opciones.textoAceptar || "Aceptar";
            acciones.append(botonCancelar, botonAceptar);
            caja.appendChild(acciones);

            fondo.appendChild(caja);
            document.body.appendChild(fondo);
            requestAnimationFrame(() => fondo.classList.add("visible"));

            // Si se exige escribir un texto exacto (ej. el serial), el botón se activa solo cuando coincide.
            function actualizarBoton() {
                if (!campo) return;
                const valor = campo.value.trim();
                botonAceptar.disabled = opciones.exigirTexto
                    ? valor.toUpperCase() !== String(opciones.exigirTexto).toUpperCase()
                    : valor === "";
            }
            if (campo) {
                campo.addEventListener("input", actualizarBoton);
                actualizarBoton();
            }

            function terminar(resultado) {
                document.removeEventListener("keydown", teclas, true);
                fondo.classList.remove("visible");
                setTimeout(() => fondo.remove(), 200);
                if (anteriorFoco && anteriorFoco.focus) anteriorFoco.focus();
                resolver(resultado);
            }
            function aceptar() {
                if (botonAceptar.disabled) return;
                terminar(campo ? campo.value.trim() : true);
            }
            function cancelar() {
                terminar(campo ? null : false);
            }
            function teclas(e) {
                if (e.key === "Escape") { e.preventDefault(); e.stopPropagation(); cancelar(); }
                else if (e.key === "Enter") {
                    // Enter activa el botón que tiene el foco (en acciones peligrosas, por defecto "Cancelar").
                    e.preventDefault(); e.stopPropagation();
                    if (document.activeElement === botonCancelar) cancelar(); else aceptar();
                }
                else if (e.key === "Tab") {
                    // Mantener el foco dentro del cuadro
                    const enfocables = [campo, botonCancelar, botonAceptar].filter(x => x && !x.disabled);
                    const i = enfocables.indexOf(document.activeElement);
                    const siguiente = e.shiftKey ? (i <= 0 ? enfocables.length - 1 : i - 1) : (i + 1) % enfocables.length;
                    e.preventDefault();
                    enfocables[siguiente].focus();
                }
            }

            botonAceptar.addEventListener("click", aceptar);
            botonCancelar.addEventListener("click", cancelar);
            fondo.addEventListener("mousedown", (e) => { if (e.target === fondo) cancelar(); });
            document.addEventListener("keydown", teclas, true);

            // Las acciones peligrosas empiezan con el foco en "Cancelar" para evitar un Enter accidental.
            setTimeout(() => (campo || (opciones.peligro ? botonCancelar : botonAceptar)).focus(), 30);
        });
    }

    window.confirmar = function (opciones) {
        return abrirDialogo({ ...opciones, conCampo: false });
    };

    window.pedirTexto = function (opciones) {
        return abrirDialogo({ ...opciones, conCampo: true });
    };
})();
