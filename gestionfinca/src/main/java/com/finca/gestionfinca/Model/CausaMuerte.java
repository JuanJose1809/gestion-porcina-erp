package com.finca.gestionfinca.Model;

/** Causa de la muerte de un lechón. Todas cuentan en las estadísticas de la madre, menos el accidente. */
public enum CausaMuerte {
    ENFERMEDAD(true),
    APLASTAMIENTO(true),
    DEFORME(true),
    ACCIDENTE(false);

    private final boolean afectaMadre;

    CausaMuerte(boolean afectaMadre) {
        this.afectaMadre = afectaMadre;
    }

    public boolean afectaMadre() {
        return afectaMadre;
    }
}
