package com.hydrorainguard.calculation;

import java.util.List;

/**
 * Deterministic runoff outputs (litres). Theoretical runoff is the gross
 * volume; collectible water is after first-flush and filtration losses.
 *
 * @param monthlyCollectibleL 12 values, litres collectible per month (losses allocated
 *                            in proportion to monthly runoff so the series sums to the annual)
 */
public record RunoffResult(
        double theoreticalRunoffL,
        double firstFlushLossL,
        double filtrationLossL,
        double collectibleWaterL,
        List<Double> monthlyCollectibleL,
        double runoffCoefficient,
        double curveNumber,
        double scsCnCrosscheckL,
        double peakRunoffRateM3Hr
) {
}
