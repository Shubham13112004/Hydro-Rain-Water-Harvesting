package com.hydrorainguard.calculation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rule-based recharge/storage recommendation engine.
 *
 * <p>Candidate structures are first filtered by hard physical constraints
 * (a percolation tank cannot fit in 2 m²), then scored by a weighted sum of
 * 0..1 suitability utilities using the audited AHP weights. Every score is
 * explainable: the per-criterion breakdown, reasons, assumptions and warnings
 * are all returned. When essential site data is missing (e.g. groundwater
 * depth), the affected structures are flagged rather than confidently ranked.</p>
 */
public final class RecommendationEngine {

    /** Below this fraction of a structure's footprint it is physically impossible. */
    private static final double SPACE_HARD_LIMIT = 0.6;

    private record StructureSpec(
            String type, String description, String installationNotes,
            boolean alwaysInclude, double minHarvestableL, double minOpenSpace,
            double rainLow, double rainHigh,
            double[] infiltrationBand, double[] depthBand) {
    }

    private static final List<StructureSpec> CATALOGUE = List.of(
            new StructureSpec(StructureType.STORAGE_TANK,
                    "A dedicated storage tank collects rooftop runoff for direct non-potable use (toilets, gardening, washing). The most cost-effective first step for any building.",
                    "Install at ground level or underground. Connect rooftop downpipes via a first-flush diverter. Provide an overflow pipe to a recharge structure.",
                    true, 0, 0, 150, 900, null, null),
            new StructureSpec(StructureType.RECHARGE_PIT,
                    "A recharge pit (1.5 m x 1.5 m x 2 m) filled with gravel and sand lets harvested water percolate into a shallow aquifer. Effective where soil drains well.",
                    "Excavate 2 m deep; fill 0.5 m gravel at bottom, 1 m stone/brick, 0.5 m sand. Inlet from tank overflow; removable cover for cleaning.",
                    false, 20000, 9, 400, 1400, new double[]{5, 40}, new double[]{1, 4, 15, 30}),
            new StructureSpec(StructureType.RECHARGE_WELL,
                    "A recharge well (200–300 mm diameter, 10–30 m deep) channels treated runoff into deeper aquifers, bypassing low-permeability surface soil.",
                    "Drill to aquifer depth; install perforated casing. Route first-flush diverter → settling tank → filter media → well. Annual cleaning required. Only where permitted.",
                    false, 60000, 4, 400, 1400, null, new double[]{5, 15, 45, 90}),
            new StructureSpec(StructureType.PERCOLATION_TANK,
                    "A large open impoundment captures runoff and allows slow percolation over a wide area. Best for large plots and community use.",
                    "Suitable for land > 100 m²; depth 1.5–3 m. Provide inlet, spillway and de-silting. Grass on bunds prevents erosion.",
                    false, 200000, 100, 500, 1500, new double[]{10, 40}, new double[]{1, 3, 25, 45}),
            new StructureSpec(StructureType.SOAK_PIT,
                    "A soak pit / French drain (1 m diameter, 1.5–2 m deep) filled with gravel is a simple low-cost option for small rooftops, dispersing water into surrounding soil.",
                    "Dig 1 m diameter x 1.5 m; line with dry brick or perforated rings; fill with 40 mm aggregate; perforated slab cover.",
                    false, 10000, 6, 300, 1200, new double[]{5, 40}, new double[]{1, 3, 20, 40})
    );

    private RecommendationEngine() {
    }

    public static List<StructureRecommendation> recommend(
            CalculationInput input,
            CalculationSettings settings,
            RunoffResult runoff,
            RechargeResult recharge,
            StorageResult storage,
            AhpResult ahp) {

        List<StructureRecommendation> results = new ArrayList<>();
        double yield = runoff.collectibleWaterL();
        double rain = input.annualRainfallMm();
        double infiltration = recharge.infiltrationRateMmHr();
        double space = input.availableLandAreaM2();
        Double depth = input.groundwaterDepthM();

        for (StructureSpec spec : CATALOGUE) {
            // Hard physical filter: footprint.
            if (spec.minOpenSpace() > 0 && space < SPACE_HARD_LIMIT * spec.minOpenSpace()
                    && !spec.alwaysInclude()) {
                continue;
            }

            Map<String, Double> raw = new LinkedHashMap<>();
            raw.put("harvestable_yield", yield);
            raw.put("annual_rainfall", rain);
            raw.put("soil_infiltration", infiltration);
            raw.put("open_space", space);
            raw.put("groundwater_depth", depth != null ? depth : 0.0);

            Map<String, Double> utils = utilities(spec, input, yield, rain, infiltration, space, depth);

            double score = 0.0;
            List<CriterionScore> criteria = new ArrayList<>();
            for (String c : AhpMath.CRITERIA) {
                double w = ahp.weights().get(c);
                score += w * utils.get(c);
                criteria.add(new CriterionScore(c, round(raw.get(c), 3), round(utils.get(c), 3), w));
            }

            List<String> reasons = reasons(spec, input, yield, infiltration, space, utils);
            List<String> assumptions = assumptions(input, spec);
            List<String> warnings = warnings(spec, input, space, infiltration, depth, yield);

            Map<String, Object> dimensions = dimensions(spec.type(), input, storage);
            double installCost = installationCost(spec.type(), settings, storage);
            double maintenance = installCost * settings.maintenanceFraction();

            results.add(new StructureRecommendation(
                    spec.type(), round(clamp01(score) * 100.0, 1), 0,
                    spec.description(), spec.installationNotes(), dimensions,
                    criteria, reasons, assumptions, warnings,
                    round(installCost, 2), round(maintenance, 2)));
        }

        results.sort(Comparator.comparingDouble(StructureRecommendation::suitabilityScore).reversed());
        List<StructureRecommendation> ranked = new ArrayList<>(results.size());
        for (int i = 0; i < results.size(); i++) {
            StructureRecommendation r = results.get(i);
            ranked.add(new StructureRecommendation(
                    r.structureType(), r.suitabilityScore(), i + 1, r.description(),
                    r.installationNotes(), r.dimensions(), r.criteria(), r.reasons(),
                    r.assumptions(), r.warnings(), r.installationCostInr(), r.annualMaintenanceInr()));
        }
        return ranked;
    }

    private static Map<String, Double> utilities(
            StructureSpec spec, CalculationInput input,
            double yield, double rain, double infiltration, double space, Double depth) {

        Map<String, Double> u = new LinkedHashMap<>();

        // 1. Yield vs the volume the structure is sized for.
        if (spec.minHarvestableL() > 0) {
            u.put("harvestable_yield",
                    clamp01((yield - 0.4 * spec.minHarvestableL()) / (1.1 * spec.minHarvestableL())));
        } else {
            u.put("harvestable_yield", 1.0);
        }
        // 2. Rainfall band.
        u.put("annual_rainfall", AhpMath.ramp(rain, spec.rainLow(), spec.rainHigh()));
        // 3. Soil infiltration (recharge structures only).
        u.put("soil_infiltration", spec.infiltrationBand() != null
                ? AhpMath.ramp(infiltration, spec.infiltrationBand()[0], spec.infiltrationBand()[1])
                : 1.0);
        // 4. Open space vs footprint.
        u.put("open_space", spec.minOpenSpace() > 0
                ? AhpMath.ramp(space, 0.5 * spec.minOpenSpace(), 1.5 * spec.minOpenSpace())
                : 1.0);
        // 5. Groundwater depth window. Unknown depth -> neutral 0.5 (provisional).
        if (spec.depthBand() != null) {
            u.put("groundwater_depth", depth != null
                    ? AhpMath.trapezoid(depth, spec.depthBand()[0], spec.depthBand()[1],
                            spec.depthBand()[2], spec.depthBand()[3])
                    : 0.5);
        } else {
            u.put("groundwater_depth", 1.0);
        }
        return u;
    }

    private static List<String> reasons(StructureSpec spec, CalculationInput input,
                                        double yield, double infiltration, double space,
                                        Map<String, Double> utils) {
        List<String> reasons = new ArrayList<>();
        if (utils.get("harvestable_yield") >= 0.7)
            reasons.add(String.format("Annual collectible yield of %.0f L comfortably meets this structure's sizing requirement.", yield));
        if (utils.get("annual_rainfall") >= 0.7)
            reasons.add(String.format("Annual rainfall of %.0f mm is well within the suitable range.", input.annualRainfallMm()));
        if (spec.infiltrationBand() != null && utils.get("soil_infiltration") >= 0.7)
            reasons.add(String.format("Soil infiltration of %.1f mm/hr supports effective percolation.", infiltration));
        if (spec.minOpenSpace() > 0 && utils.get("open_space") >= 0.7)
            reasons.add(String.format("Available open space of %.0f m² exceeds the ideal footprint.", space));
        if (spec.alwaysInclude())
            reasons.add("Storage is the primary collection step and is recommended for every rooftop catchment.");
        if (reasons.isEmpty())
            reasons.add("Included as a candidate; see criterion scores and warnings for site-specific suitability.");
        return reasons;
    }

    private static List<String> assumptions(CalculationInput input, StructureSpec spec) {
        List<String> a = new ArrayList<>();
        if (input.infiltrationRateMmHr() == null)
            a.add("Infiltration rate uses the default for " + input.soilType().label()
                    + " soil; a measured site value would refine this.");
        a.add("Costs are planning estimates in INR and vary by region and contractor.");
        if (spec.depthBand() != null)
            a.add("Suitability assumes the stated groundwater depth is representative of the site.");
        return a;
    }

    private static List<String> warnings(StructureSpec spec, CalculationInput input,
                                         double space, double infiltration, Double depth, double yield) {
        List<String> w = new ArrayList<>();
        if (spec.depthBand() != null && depth == null)
            w.add("Groundwater depth not provided — suitability is provisional. Confirm depth before installation.");
        if (spec.minOpenSpace() > 0 && space < spec.minOpenSpace())
            w.add(String.format("Available space (%.0f m²) is below the ideal footprint (%.0f m²).", space, spec.minOpenSpace()));
        if (spec.infiltrationBand() != null && infiltration < spec.infiltrationBand()[0])
            w.add(String.format("Low infiltration (%.1f mm/hr) limits recharge effectiveness; consider storage instead.", infiltration));
        if (spec.minHarvestableL() > 0 && yield < spec.minHarvestableL())
            w.add(String.format("Collectible yield (%.0f L) is below the volume this structure is typically sized for (%.0f L).", yield, spec.minHarvestableL()));
        if (StructureType.RECHARGE_WELL.equals(spec.type()))
            w.add("Recharge wells require local regulatory permission and proper filtration to protect groundwater quality.");
        return w;
    }

    private static Map<String, Object> dimensions(String type, CalculationInput input, StorageResult storage) {
        Map<String, Object> d = new LinkedHashMap<>();
        switch (type) {
            case StructureType.STORAGE_TANK -> {
                double volumeL = Math.max(storage.storageRequirementL(), 1000.0);
                double volumeM3 = volumeL / 1000.0;
                d.put("volume_l", round(volumeL, 0));
                d.put("volume_m3", round(volumeM3, 2));
                d.put("depth_m", 2.0);
                d.put("diameter_m", round(Math.sqrt(4 * volumeM3 / (Math.PI * 2)), 2));
                d.put("material", "RCC / PVC");
            }
            case StructureType.RECHARGE_PIT -> {
                d.put("length_m", 1.5);
                d.put("width_m", 1.5);
                d.put("depth_m", 2.0);
                d.put("filter_layers", "0.5 m gravel + 1.0 m stone + 0.5 m sand");
            }
            case StructureType.RECHARGE_WELL -> {
                double depth = input.groundwaterDepthM() != null ? input.groundwaterDepthM() : 20.0;
                d.put("diameter_mm", 250);
                d.put("depth_m", round(Math.max(depth + 5, 20), 1));
                d.put("casing_type", "MS perforated pipe");
            }
            case StructureType.PERCOLATION_TANK -> {
                double area = Math.min(input.availableLandAreaM2() * 0.3, 200.0);
                d.put("surface_area_m2", round(area, 1));
                d.put("depth_m", 2.5);
                d.put("storage_volume_m3", round(area * 2.5 * 0.6, 1));
            }
            case StructureType.SOAK_PIT -> {
                d.put("diameter_m", 1.0);
                d.put("depth_m", 1.5);
                d.put("fill_material", "40 mm stone aggregate");
            }
            default -> {
            }
        }
        return d;
    }

    private static double installationCost(String type, CalculationSettings s, StorageResult storage) {
        if (StructureType.STORAGE_TANK.equals(type)) {
            double volumeL = Math.max(storage.storageRequirementL(), 1000.0);
            return Math.max(s.tankMinimumCostInr(), s.tankCostPerLitre() * volumeL) + s.filterUnitCostInr();
        }
        return s.baseCost(type);
    }

    private static double clamp01(double x) {
        return Math.max(0.0, Math.min(1.0, x));
    }

    private static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
