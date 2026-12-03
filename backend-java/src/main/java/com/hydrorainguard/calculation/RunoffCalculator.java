package com.hydrorainguard.calculation;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic rooftop runoff calculation.
 *
 * <p>Primary method — Rational / volumetric (CGWB, 2007):
 * <pre>runoff (L) = rainfall (mm) x rooftop area (m²) x runoff coefficient</pre>
 * because 1 mm of rain over 1 m² is exactly 1 litre.</p>
 *
 * <p>Cross-check — SCS Curve Number (USDA-NRCS TR-55 eq. 2-4), applied to
 * monthly totals and reported alongside (never silently replacing) the
 * Rational result. Applying CN to monthly rather than daily totals is an
 * approximation, which is why both numbers are shown.</p>
 */
public final class RunoffCalculator {

    private RunoffCalculator() {
    }

    public static RunoffResult calculate(CalculationInput input, CalculationSettings s) {
        double area = input.rooftopAreaM2();
        double c = input.runoffCoefficient();
        double annualMm = input.annualRainfallMm();

        double theoretical = annualMm * area * c;

        // Monthly gross runoff. Without monthly data we assume a uniform
        // distribution (documented as an assumption by the engine).
        double[] monthlyGross = new double[12];
        double[] monthlyMm = monthlyRainfall(input);
        for (int i = 0; i < 12; i++) {
            monthlyGross[i] = monthlyMm[i] * area * c;
        }

        // First-flush: discard the first `firstFlushDepthMm` of runoff per event.
        double firstFlush = s.firstFlushDepthMm() * area * c * s.rainEventsPerYear();
        firstFlush = Math.min(firstFlush, theoretical);

        double afterFirstFlush = theoretical - firstFlush;
        double filtration = afterFirstFlush * s.filtrationLossFraction();
        double collectible = afterFirstFlush - filtration;

        // Allocate the total loss across months in proportion to gross runoff,
        // so the monthly collectible series sums exactly to the annual figure.
        double totalLoss = theoretical - collectible;
        List<Double> monthlyCollectible = new ArrayList<>(12);
        for (int i = 0; i < 12; i++) {
            double share = theoretical > 0 ? monthlyGross[i] / theoretical : 0.0;
            monthlyCollectible.add(round(Math.max(0.0, monthlyGross[i] - totalLoss * share), 2));
        }

        // SCS-CN cross-check on monthly totals.
        double cn = input.roofType().curveNumber();
        double scsAnnual = 0.0;
        for (int i = 0; i < 12; i++) {
            scsAnnual += scsCnRunoffMm(monthlyMm[i], cn) * area;
        }

        // Peak runoff rate Q = C x i x A (m³/hr) using the wettest month.
        double peakMonthMm = 0.0;
        for (double v : monthlyMm) peakMonthMm = Math.max(peakMonthMm, v);
        double peakIntensityMmHr = (peakMonthMm / (30.0 * 24.0)) * s.peakIntensityFactor();
        double peakQ = c * (peakIntensityMmHr / 1000.0) * area;

        return new RunoffResult(
                round(theoretical, 2),
                round(firstFlush, 2),
                round(filtration, 2),
                round(collectible, 2),
                monthlyCollectible,
                c,
                cn,
                round(scsAnnual, 2),
                round(peakQ, 4)
        );
    }

    /**
     * SCS Curve Number runoff depth (mm): S = 25400/CN - 254, Ia = 0.2 S,
     * Q = (P - Ia)² / (P - Ia + S) for P &gt; Ia, else 0.
     */
    public static double scsCnRunoffMm(double rainfallMm, double curveNumber) {
        if (curveNumber <= 0 || curveNumber > 100) return 0.0;
        double retention = Math.max(0.0, 25400.0 / curveNumber - 254.0);
        double initialAbstraction = 0.2 * retention;
        if (rainfallMm <= initialAbstraction) return 0.0;
        double excess = rainfallMm - initialAbstraction;
        return (excess * excess) / (excess + retention);
    }

    private static double[] monthlyRainfall(CalculationInput input) {
        double[] out = new double[12];
        if (input.monthlyRainfallMm() != null) {
            for (int i = 0; i < 12; i++) out[i] = input.monthlyRainfallMm().get(i);
        } else {
            double uniform = input.annualRainfallMm() / 12.0;
            for (int i = 0; i < 12; i++) out[i] = uniform;
        }
        return out;
    }

    private static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
