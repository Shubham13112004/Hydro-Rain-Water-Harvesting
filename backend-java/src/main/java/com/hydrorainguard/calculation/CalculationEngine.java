package com.hydrorainguard.calculation;

import java.util.ArrayList;
import java.util.List;

/**
 * Facade over the deterministic calculation engine. This is the single entry
 * point used by the service layer; it produces the complete authoritative
 * result set for one assessment.
 *
 * <p>Pure Java: no Spring, no database, no network. The LLM can never reach
 * into this engine or replace its outputs.</p>
 */
public final class CalculationEngine {

    private final CalculationSettings settings;

    public CalculationEngine() {
        this(CalculationSettings.defaults());
    }

    public CalculationEngine(CalculationSettings settings) {
        this.settings = settings;
    }

    public CalculationOutput calculate(CalculationInput input) {
        RunoffResult runoff = RunoffCalculator.calculate(input, settings);
        DemandResult demand = WaterDemandCalculator.calculate(input);
        RechargeResult recharge = RechargeCalculator.calculate(input, settings);
        StorageResult storage = StorageCalculator.calculate(
                runoff.monthlyCollectibleL(), demand.monthlyDemandL(),
                input.existingStorageCapacityL(), settings.storageBufferDays());
        AhpResult ahp = AhpMath.compute();
        List<StructureRecommendation> recommendations =
                RecommendationEngine.recommend(input, settings, runoff, recharge, storage, ahp);
        CostResult cost = CostCalculator.calculate(input, settings, recharge, storage, recommendations);

        return new CalculationOutput(
                runoff, demand, recharge, storage, cost, recommendations, ahp,
                missingInformation(input), globalAssumptions(input), CalculationOutput.VERSION);
    }

    private List<String> missingInformation(CalculationInput input) {
        List<String> missing = new ArrayList<>();
        if (!input.hasGroundwaterDepth())
            missing.add("Groundwater depth (m) — required to confirm recharge-structure suitability; "
                    + "recharge rankings are provisional until it is provided.");
        if (input.monthlyRainfallMm() == null)
            missing.add("Monthly rainfall distribution — a uniform profile was assumed. Provide monthly "
                    + "data or use the external rainfall source for accurate monthly availability.");
        return missing;
    }

    private List<String> globalAssumptions(CalculationInput input) {
        List<String> a = new ArrayList<>();
        a.add(String.format("First-flush loss: %.1f mm of runoff discarded per rain event, %d events/year.",
                settings.firstFlushDepthMm(), settings.rainEventsPerYear()));
        a.add(String.format("Filtration loss: %.0f%% of post-first-flush water.", settings.filtrationLossFraction() * 100));
        a.add(String.format("Recharge assumes %d rainy days/year at %.0f h/day, capped at %.0f%% of rainfall on open land.",
                settings.rechargeRainyDays(), settings.rechargeHoursPerDay(), settings.rechargeEfficiency() * 100));
        if (input.infiltrationRateMmHr() == null)
            a.add("Soil infiltration uses the default for " + input.soilType().label() + " soil (no measured value supplied).");
        if (input.monthlyRainfallMm() == null)
            a.add("Monthly rainfall assumed uniform across the year (no monthly data supplied).");
        a.add("Runoff follows the Rational/volumetric method (CGWB, 2007); SCS-CN (TR-55) is shown as a cross-check.");
        return a;
    }
}
