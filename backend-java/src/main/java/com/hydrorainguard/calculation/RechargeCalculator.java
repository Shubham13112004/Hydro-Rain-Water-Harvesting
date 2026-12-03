package com.hydrorainguard.calculation;

/**
 * Groundwater recharge potential from open-land infiltration.
 *
 * <p>Infiltration capacity = infiltration rate (mm/hr) x open area (m²) x
 * effective recharge hours. Because 1 mm x 1 m² = 1 litre, this is directly
 * litres. It is capped by the rainfall actually falling on the open area
 * (you cannot infiltrate more water than arrives), times an efficiency factor.</p>
 *
 * <p>The feasibility score is a transparent 0..100 rule sum (depth, soil,
 * space, rainfall). When groundwater depth is unknown the depth component is
 * omitted and the engine records that information is missing.</p>
 */
public final class RechargeCalculator {

    private RechargeCalculator() {
    }

    public static RechargeResult calculate(CalculationInput input, CalculationSettings s) {
        double ks = input.effectiveInfiltrationRate();
        double land = input.availableLandAreaM2();
        double hours = s.rechargeRainyDays() * s.rechargeHoursPerDay();

        double infiltrationCapacity = ks * land * hours;                 // litres
        double rainfallOnLand = input.annualRainfallMm() * land;          // litres
        double maxFromRain = rainfallOnLand * s.rechargeEfficiency();
        double annual = Math.min(infiltrationCapacity, maxFromRain);
        double daily = annual / 365.0;

        double score = feasibilityScore(input, s);
        String aquifer = aquiferType(input.groundwaterDepthM());

        return new RechargeResult(
                round(annual, 2), round(daily, 2), ks, round(score, 1), aquifer);
    }

    private static double feasibilityScore(CalculationInput input, CalculationSettings s) {
        double score = 0.0;
        Double depth = input.groundwaterDepthM();
        if (depth != null) {
            if (depth > 20) score += 30;
            else if (depth > 10) score += 20;
            else if (depth > 5) score += 10;
        }
        switch (input.soilType()) {
            case SANDY, GRAVELLY -> score += 35;
            case LOAMY -> score += 20;
            case SILTY -> score += 10;
            case CLAY -> score += 0;
        }
        double land = input.availableLandAreaM2();
        if (land > 200) score += 20;
        else if (land > 50) score += 15;
        else if (land > 20) score += 10;

        double rain = input.annualRainfallMm();
        if (rain > 1500) score += 15;
        else if (rain > 700) score += 10;
        else score += 5;

        return Math.min(100.0, score);
    }

    private static String aquiferType(Double depth) {
        if (depth == null) return "Unknown (groundwater depth not provided)";
        if (depth < 10) return "Phreatic (unconfined) aquifer";
        if (depth < 30) return "Semi-confined aquifer";
        return "Confined aquifer";
    }

    private static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
