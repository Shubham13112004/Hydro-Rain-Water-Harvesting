package com.hydrorainguard.calculation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Economic analysis (INR). All figures are estimates under stated assumptions.
 *
 * <p>The water tariff is a <b>blended avoided cost</b>, not a municipal tariff:
 * harvesting avoids the marginal (often tanker) litre first, so billing the
 * whole harvest at the cheap municipal rate would understate the benefit.
 * Groundwater recharge is an indirect benefit and is valued conservatively at
 * a fraction of the tariff. Savings are potential, never guaranteed.</p>
 */
public final class CostCalculator {

    private CostCalculator() {
    }

    public static CostResult calculate(
            CalculationInput input,
            CalculationSettings s,
            RechargeResult recharge,
            StorageResult storage,
            List<StructureRecommendation> recommendations) {

        double tariff = input.effectiveTariff(s.defaultWaterTariffPerKl());

        Optional<StructureRecommendation> tank = recommendations.stream()
                .filter(r -> StructureType.STORAGE_TANK.equals(r.structureType())).findFirst();
        Optional<StructureRecommendation> rechargeStructure = recommendations.stream()
                .filter(r -> !StructureType.STORAGE_TANK.equals(r.structureType())).findFirst();

        // --- Capital cost (component-wise) --------------------------------
        List<CostComponent> components = new ArrayList<>();
        double tankCost = tank.map(StructureRecommendation::installationCostInr).orElse(0.0);
        if (tankCost > 0) components.add(new CostComponent("Storage tank + first-flush filter", round(tankCost, 2)));

        double rechargeCost = rechargeStructure.map(StructureRecommendation::installationCostInr).orElse(0.0);
        if (rechargeCost > 0)
            components.add(new CostComponent("Recharge: " + rechargeStructure.get().structureType(), round(rechargeCost, 2)));

        double perimeter = Math.sqrt(input.rooftopAreaM2()) * 4.0;
        double plumbing = perimeter * s.plumbingRatePerM();
        components.add(new CostComponent("Plumbing / conveyance", round(plumbing, 2)));

        double total = tankCost + rechargeCost + plumbing;

        // --- Annual benefit ------------------------------------------------
        double usedL = storage.storageLimitedWaterL();
        double annualSavings = (usedL / 1000.0) * tariff;

        // Only surplus water that the ground can actually accept is recharged.
        double rechargedL = Math.min(storage.surplusWaterL(), recharge.annualRechargePotentialL());
        double rechargeValue = (rechargedL / 1000.0) * tariff * s.rechargeValueFactor();

        double maintenance = total * s.maintenanceFraction();
        double netAnnual = annualSavings + rechargeValue - maintenance;

        Double payback = netAnnual > 0 ? round(total / netAnnual, 2) : null;
        double roi = total > 0 ? ((netAnnual * s.roiHorizonYears() - total) / total) * 100.0 : 0.0;
        boolean viable = payback != null && payback <= s.roiHorizonYears();

        List<Scenario> scenarios = scenarios(s, tankCost, rechargeCost, plumbing,
                annualSavings, rechargeValue, maintenance, tariff);

        List<String> assumptions = List.of(
                String.format("Blended avoided water cost of ₹%.2f per 1000 L (override per assessment).", tariff),
                String.format("Annual maintenance assumed at %.0f%% of capital cost.", s.maintenanceFraction() * 100),
                String.format("Recharge valued conservatively at %.0f%% of the water tariff.", s.rechargeValueFactor() * 100),
                String.format("ROI computed over a %d-year horizon.", s.roiHorizonYears()),
                "All costs and savings are planning estimates, not guaranteed outcomes."
        );

        return new CostResult(
                round(total, 2), components, round(maintenance, 2),
                round(usedL, 2), round(annualSavings, 2), round(rechargeValue, 2),
                round(netAnnual, 2), payback, round(roi, 1), viable, round(tariff, 2),
                scenarios, assumptions);
    }

    private static List<Scenario> scenarios(
            CalculationSettings s, double tankCost, double rechargeCost, double plumbing,
            double annualSavings, double rechargeValue, double maintenance, double tariff) {

        List<Scenario> out = new ArrayList<>();

        // 1. Storage only — direct use, no recharge structure.
        double storageOnlyCost = tankCost + plumbing;
        double storageOnlyMaint = storageOnlyCost * s.maintenanceFraction();
        double storageOnlyNet = annualSavings - storageOnlyMaint;
        out.add(new Scenario("Storage only",
                "Tank + plumbing for direct non-potable use; no recharge structure.",
                round(storageOnlyCost, 2), round(annualSavings, 2),
                storageOnlyNet > 0 ? round(storageOnlyCost / storageOnlyNet, 2) : null));

        // 2. Storage + recharge — the recommended combined system.
        double combinedCost = tankCost + rechargeCost + plumbing;
        double combinedNet = annualSavings + rechargeValue - maintenance;
        out.add(new Scenario("Storage + recharge (recommended)",
                "Tank for direct use plus a recharge structure for surplus water.",
                round(combinedCost, 2), round(annualSavings + rechargeValue, 2),
                combinedNet > 0 ? round(combinedCost / combinedNet, 2) : null));

        // 3. Low-cost recharge only — soak pit, no storage.
        double soakCost = s.baseCost(StructureType.SOAK_PIT) + plumbing;
        double soakMaint = soakCost * s.maintenanceFraction();
        double soakNet = rechargeValue - soakMaint;
        out.add(new Scenario("Low-cost recharge only",
                "Soak pit / French drain for surplus water; no direct-use storage.",
                round(soakCost, 2), round(rechargeValue, 2),
                soakNet > 0 ? round(soakCost / soakNet, 2) : null));

        return out;
    }

    private static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
