package com.hydrorainguard.calculation;

/**
 * Soil types with typical saturated infiltration rates (mm/hr).
 * These are planning defaults; a measured site value always overrides them.
 */
public enum SoilType {
    SANDY(25.0, "Sandy"),
    GRAVELLY(30.0, "Gravelly"),
    LOAMY(12.5, "Loamy"),
    SILTY(6.5, "Silty"),
    CLAY(2.5, "Clay");

    private final double infiltrationRateMmHr;
    private final String label;

    SoilType(double infiltrationRateMmHr, String label) {
        this.infiltrationRateMmHr = infiltrationRateMmHr;
        this.label = label;
    }

    public double infiltrationRateMmHr() {
        return infiltrationRateMmHr;
    }

    public String label() {
        return label;
    }
}
