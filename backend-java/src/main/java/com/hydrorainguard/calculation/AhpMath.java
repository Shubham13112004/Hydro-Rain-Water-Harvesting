package com.hydrorainguard.calculation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Analytic Hierarchy Process (Saaty, 1980) — geometric-mean weights and a
 * consistency check. Deterministic and auditable: the pairwise matrix is
 * stated openly and its consistency ratio (CR) must be &le; 0.10.
 *
 * <p>This is a published multi-criteria decision method, <b>not</b> machine
 * learning: no training data, no fitted parameters.</p>
 */
public final class AhpMath {

    public static final List<String> CRITERIA = List.of(
            "harvestable_yield",
            "annual_rainfall",
            "soil_infiltration",
            "open_space",
            "groundwater_depth"
    );

    /** Upper-triangle judgements (Saaty 1–9 scale); reciprocals fill the rest. */
    private static final Map<String, Double> UPPER = Map.ofEntries(
            Map.entry("harvestable_yield|annual_rainfall", 2.0),
            Map.entry("harvestable_yield|soil_infiltration", 3.0),
            Map.entry("harvestable_yield|open_space", 4.0),
            Map.entry("harvestable_yield|groundwater_depth", 5.0),
            Map.entry("annual_rainfall|soil_infiltration", 2.0),
            Map.entry("annual_rainfall|open_space", 3.0),
            Map.entry("annual_rainfall|groundwater_depth", 4.0),
            Map.entry("soil_infiltration|open_space", 2.0),
            Map.entry("soil_infiltration|groundwater_depth", 3.0),
            Map.entry("open_space|groundwater_depth", 2.0)
    );

    /** Saaty's random consistency index by matrix order. */
    private static final double[] RANDOM_INDEX = {0, 0, 0, 0.58, 0.90, 1.12, 1.24, 1.32, 1.41, 1.45, 1.49};

    private AhpMath() {
    }

    public static double[][] buildPairwiseMatrix() {
        int n = CRITERIA.size();
        double[][] m = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (i == j) {
                    m[i][j] = 1.0;
                } else {
                    String key = CRITERIA.get(i) + "|" + CRITERIA.get(j);
                    String rev = CRITERIA.get(j) + "|" + CRITERIA.get(i);
                    if (UPPER.containsKey(key)) m[i][j] = UPPER.get(key);
                    else if (UPPER.containsKey(rev)) m[i][j] = 1.0 / UPPER.get(rev);
                    else m[i][j] = 1.0;
                }
            }
        }
        return m;
    }

    public static AhpResult compute() {
        double[][] matrix = buildPairwiseMatrix();
        int n = matrix.length;

        // Geometric mean of each row, normalised to weights.
        double[] gm = new double[n];
        double total = 0.0;
        for (int i = 0; i < n; i++) {
            double prod = 1.0;
            for (int j = 0; j < n; j++) prod *= matrix[i][j];
            gm[i] = Math.pow(prod, 1.0 / n);
            total += gm[i];
        }
        double[] w = new double[n];
        for (int i = 0; i < n; i++) w[i] = gm[i] / total;

        // Principal eigenvalue: mean of (A w)_i / w_i.
        double lambdaSum = 0.0;
        for (int i = 0; i < n; i++) {
            double aw = 0.0;
            for (int j = 0; j < n; j++) aw += matrix[i][j] * w[j];
            lambdaSum += aw / w[i];
        }
        double lambdaMax = lambdaSum / n;
        double ci = n > 1 ? (lambdaMax - n) / (n - 1) : 0.0;
        double ri = n < RANDOM_INDEX.length ? RANDOM_INDEX[n] : 1.49;
        double cr = ri > 0 ? ci / ri : 0.0;

        Map<String, Double> weights = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) weights.put(CRITERIA.get(i), round(w[i], 4));

        return new AhpResult(
                "Analytic Hierarchy Process (Saaty, 1980) — geometric-mean weights, consistency-checked",
                CRITERIA,
                weights,
                matrix,
                round(lambdaMax, 4),
                round(ci, 4),
                round(cr, 4),
                cr <= 0.10
        );
    }

    // --- utility functions -------------------------------------------------

    public static double clamp01(double x) {
        return Math.max(0.0, Math.min(1.0, x));
    }

    /** 0 at/below low, 1 at/above high, linear between. */
    public static double ramp(double value, double low, double high) {
        if (high <= low) return value >= high ? 1.0 : 0.0;
        return clamp01((value - low) / (high - low));
    }

    /** Trapezoidal utility: 0 below a, rise [a,b], flat [b,c], fall [c,d], 0 above d. */
    public static double trapezoid(double value, double a, double b, double c, double d) {
        double left = b <= a ? (value >= a ? 1.0 : 0.0) : clamp01((value - a) / (b - a));
        double right = d <= c ? (value <= c ? 1.0 : 0.0) : clamp01((d - value) / (d - c));
        return Math.min(left, right);
    }

    private static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
