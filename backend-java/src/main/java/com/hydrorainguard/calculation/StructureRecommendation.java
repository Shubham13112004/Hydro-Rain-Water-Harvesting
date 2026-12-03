package com.hydrorainguard.calculation;

import java.util.List;
import java.util.Map;

/**
 * A ranked recharge/storage structure with transparent reasoning.
 * Scores come from the deterministic AHP engine, never from the LLM.
 */
public record StructureRecommendation(
        String structureType,
        double suitabilityScore,
        int rank,
        String description,
        String installationNotes,
        Map<String, Object> dimensions,
        List<CriterionScore> criteria,
        List<String> reasons,
        List<String> assumptions,
        List<String> warnings,
        double installationCostInr,
        double annualMaintenanceInr
) {
}
