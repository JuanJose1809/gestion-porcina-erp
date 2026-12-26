package com.finca.gestionfinca.Service;

import com.finca.gestionfinca.Dto.CerdaRequestDTO;
import com.finca.gestionfinca.Dto.CerdaResponseDTO;
import com.finca.gestionfinca.Dto.InseminacionRequestDTO;
import com.finca.gestionfinca.Dto.PartoRequestDTO;
import com.finca.gestionfinca.Dto.RegistroCerdaCompletoDTO;
import com.finca.gestionfinca.Model.Cerda;
import com.finca.gestionfinca.Model.EstadoCerda;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registra una cerda nueva directamente en el estado en que ya está (por ejemplo, ya gestante).
 *
 * Antes el frontend hacía 2, 3 o más peticiones seguidas; si una fallaba, la cerda quedaba
 * creada a medias. Ahora todo pasa en una sola transacción: o se guarda todo, o nada.
 */
@Service
@RequiredArgsConstructor
public class RegistroCerdaService {

    private final CerdaService cerdaService;
    private final InseminacionService inseminacionService;
    private final PartoService partoService;

    @Transactional
    public CerdaResponseDTO registrar(RegistroCerdaCompletoDTO req) {
        EstadoCerda estado = req.estadoActual();
        String serial = req.serial().trim().toUpperCase();

        // Una cerda en lactancia registrada sin inseminación se crea como gestante para poder parir.
        boolean lactanciaSinInseminacion = estado == EstadoCerda.LACTANCIA && req.inseminacion() == null;
        EstadoCerda estadoInicial = lactanciaSinInseminacion ? EstadoCerda.GESTACION : EstadoCerda.VACIA;

        Cerda cerda = cerdaService.crearCerda(new CerdaRequestDTO(
                serial, req.ubicacion(), estadoInicial, "BUENA", null,
                cerdaService.bandaParaEstado(req.bandaId(), estado) != null ? req.bandaId() : null), req.partosPrevios());

        switch (estado) {
            case VACIA -> { /* nada más que hacer */ }
            case CON_PRODUCTO -> cerdaService.iniciarProducto(serial, req.fechaInicioProducto(), req.fechaFinProducto());
            case EN_CALOR -> cerdaService.marcarEnCalor(cerda, req.fechaInicioCalor());
            case INSEMINADA, GESTACION -> {
                inseminar(cerda, req);
                if (estado == EstadoCerda.GESTACION) {
                    int recelos = req.recelosValidados() != null ? req.recelosValidados() : 1;
                    if (recelos < 1 || recelos > 2) {
                        throw new IllegalArgumentException("Los recelos validados deben ser 1 o 2.");
                    }
                    for (int i = 0; i < recelos; i++) {
                        cerdaService.registrarRecelo(serial, true, null);
                    }
                }
            }
            case LACTANCIA -> {
                if (!lactanciaSinInseminacion) {
                    inseminar(cerda, req);
                    cerdaService.registrarRecelo(serial, true, null);
                }
                if (req.parto() == null) {
                    throw new IllegalArgumentException("Para registrar una cerda en LACTANCIA se necesitan los datos del parto.");
                }
                PartoRequestDTO p = req.parto();
                partoService.registrarParto(new PartoRequestDTO(
                        serial, req.bandaId(), p.fechaPartoReal(), p.nacidosVivos(), p.nacidosMuertos(),
                        p.sacrificados(), p.momias(), p.pesoPromedioNacimiento(), p.observaciones(), p.crias()));
            }
            default -> throw new IllegalArgumentException("Estado no soportado para registro: " + estado);
        }

        return cerdaService.obtenerPorSerial(serial);
    }

    private void inseminar(Cerda cerda, RegistroCerdaCompletoDTO req) {
        InseminacionRequestDTO ins = req.inseminacion();
        if (ins == null) {
            throw new IllegalArgumentException("Faltan los datos de la inseminación.");
        }
        // Para poder inseminarla, primero queda en calor el mismo día de la inseminación.
        cerdaService.marcarEnCalor(cerda, ins.fechaInseminacion());
        inseminacionService.registrarInseminacion(new InseminacionRequestDTO(
                cerda.getSerial(), ins.fechaInseminacion(), ins.horario(), ins.encargado(),
                ins.tipoSemen(), ins.numeroCiclo(), ins.costoInseminacion(), ins.observaciones()));
    }
}
