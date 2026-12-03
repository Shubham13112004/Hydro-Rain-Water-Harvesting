package com.hydrorainguard.calculation;

import java.util.List;

/**
 * Complete deterministic output of one assessment. This is the authoritative
 * numerical result set; the AI layer may explain it but must never replace it.
 *
 * @param missingInformation site inputs that were absent and limit confidence
 * @param calculationVersion engine version, for reproducibility of stored results
 */
public record CalculationOutput(
        RunoffResult runoff,
        DemandResult demand,
        RechargeResult recharge,
        StorageResult storage,
        CostResult cost,
        List<StructureRecommendation> recommendations,
        AhpResult ahp,
        List<String> missingInformation,
        List<String> assumptions,
        String calculationVersion
) {
    public static final String VERSION = "1.0.0";
}
