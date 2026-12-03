package com.hydrorainguard.calculation;

import java.util.List;
import java.util.Objects;

/**
 * Immutable, validated inputs to the deterministic calculation engine.
 *
 * <p>This is a pure value object: no Spring, no JPA, no database. The engine
 * is therefore trivially unit-testable and can never be influenced by the LLM.</p>
 *
 * @param rooftopAreaM2            rooftop catchment area (m²), &gt; 0
 * @param roofType                 roof cover (drives default coefficient/CN)
 * @param runoffCoefficient        effective runoff coefficient (0..1]; may override roof default
 * @param annualRainfallMm         annual rainfall (mm), &ge; 0
 * @param monthlyRainfallMm        12 monthly totals (mm) summing to ~annualRainfallMm; nullable
 * @param householdMembers         number of people, &ge; 1
 * @param dailyWaterRequirementLpd litres per person per day, &gt; 0
 * @param availableLandAreaM2      open land available for recharge (m²), &ge; 0
 * @param soilType                 soil class (drives default infiltration)
 * @param infiltrationRateMmHr     measured infiltration (mm/hr); null uses soil default
 * @param groundwaterDepthM        depth to water table (m); null = unknown (triggers warnings)
 * @param existingStorageCapacityL existing usable storage (L), &ge; 0
 * @param waterTariffPerKl         avoided water cost (INR/kL); null uses default
 */
public record CalculationInput(
        double rooftopAreaM2,
        RoofType roofType,
        double runoffCoefficient,
        double annualRainfallMm,
        List<Double> monthlyRainfallMm,
        int householdMembers,
        double dailyWaterRequirementLpd,
        double availableLandAreaM2,
        SoilType soilType,
        Double infiltrationRateMmHr,
        Double groundwaterDepthM,
        double existingStorageCapacityL,
        Double waterTariffPerKl
) {
    public CalculationInput {
        Objects.requireNonNull(roofType, "roofType");
        Objects.requireNonNull(soilType, "soilType");
        if (rooftopAreaM2 <= 0) throw new IllegalArgumentException("rooftopAreaM2 must be > 0");
        if (runoffCoefficient <= 0 || runoffCoefficient > 1)
            throw new IllegalArgumentException("runoffCoefficient must be in (0, 1]");
        if (annualRainfallMm < 0) throw new IllegalArgumentException("annualRainfallMm must be >= 0");
        if (householdMembers < 1) throw new IllegalArgumentException("householdMembers must be >= 1");
        if (dailyWaterRequirementLpd <= 0)
            throw new IllegalArgumentException("dailyWaterRequirementLpd must be > 0");
        if (availableLandAreaM2 < 0) throw new IllegalArgumentException("availableLandAreaM2 must be >= 0");
        if (existingStorageCapacityL < 0)
            throw new IllegalArgumentException("existingStorageCapacityL must be >= 0");
        if (monthlyRainfallMm != null && monthlyRainfallMm.size() != 12)
            throw new IllegalArgumentException("monthlyRainfallMm must have exactly 12 values");
        if (infiltrationRateMmHr != null && infiltrationRateMmHr < 0)
            throw new IllegalArgumentException("infiltrationRateMmHr must be >= 0");
        if (groundwaterDepthM != null && groundwaterDepthM < 0)
            throw new IllegalArgumentException("groundwaterDepthM must be >= 0");
        monthlyRainfallMm = monthlyRainfallMm == null ? null : List.copyOf(monthlyRainfallMm);
    }

    /** Effective infiltration rate: measured value if present, else soil default. */
    public double effectiveInfiltrationRate() {
        return infiltrationRateMmHr != null ? infiltrationRateMmHr : soilType.infiltrationRateMmHr();
    }

    /** Effective tariff: user override if present, else the supplied default. */
    public double effectiveTariff(double defaultTariff) {
        return waterTariffPerKl != null ? waterTariffPerKl : defaultTariff;
    }

    public boolean hasGroundwaterDepth() {
        return groundwaterDepthM != null;
    }
}
