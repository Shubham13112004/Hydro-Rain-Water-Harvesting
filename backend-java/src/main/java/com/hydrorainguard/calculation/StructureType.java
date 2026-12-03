package com.hydrorainguard.calculation;

/**
 * Canonical structure identifiers used across the recommendation engine,
 * cost model and persistence. Display names live in the catalogue.
 */
public final class StructureType {
    public static final String STORAGE_TANK = "Rooftop Storage Tank";
    public static final String RECHARGE_PIT = "Recharge Pit";
    public static final String RECHARGE_WELL = "Recharge Well / Borewell Recharge";
    public static final String PERCOLATION_TANK = "Percolation Tank";
    public static final String SOAK_PIT = "Soak Pit / French Drain";

    private StructureType() {
    }
}
