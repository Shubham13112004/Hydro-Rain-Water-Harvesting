package com.hydrorainguard.calculation;

/**
 * Roof cover types with their Rational-method runoff coefficient and
 * SCS Curve Number. Values follow CGWB (2007) rooftop harvesting practice
 * and USDA-NRCS TR-55 / NEH-4 Ch.10 (a hard roof is effectively an
 * impervious urban surface; a green roof behaves like good open space).
 */
public enum RoofType {
    RCC(0.90, 98.0, "Reinforced concrete cement"),
    METAL(0.85, 97.0, "Metal / GI sheet"),
    TILE(0.75, 95.0, "Clay / concrete tile"),
    GREEN(0.30, 75.0, "Green / vegetated roof"),
    ASPHALT(0.80, 96.0, "Asphalt / bitumen");

    private final double runoffCoefficient;
    private final double curveNumber;
    private final String label;

    RoofType(double runoffCoefficient, double curveNumber, String label) {
        this.runoffCoefficient = runoffCoefficient;
        this.curveNumber = curveNumber;
        this.label = label;
    }

    public double runoffCoefficient() {
        return runoffCoefficient;
    }

    public double curveNumber() {
        return curveNumber;
    }

    public String label() {
        return label;
    }
}
