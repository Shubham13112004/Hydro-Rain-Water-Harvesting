package com.hydrorainguard.calculation;

import java.util.List;
import java.util.Map;

/**
 * Analytic Hierarchy Process audit trail (Saaty, 1980). Exposed so the UI and
 * PDF can show the pairwise matrix, weights and consistency check. This is a
 * deterministic decision method, not machine learning.
 */
public record AhpResult(
        String method,
        List<String> criteria,
        Map<String, Double> weights,
        double[][] pairwiseMatrix,
        double lambdaMax,
        double consistencyIndex,
        double consistencyRatio,
        boolean consistent
) {
}
