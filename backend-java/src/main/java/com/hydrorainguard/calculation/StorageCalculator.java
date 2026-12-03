package com.hydrorainguard.calculation;

import java.util.ArrayList;
import java.util.List;

/**
 * Monthly storage balance and recommended storage sizing.
 *
 * <p><b>Bucket simulation</b> (uses existing storage): each month, collectible
 * water is added; demand is met first; the remainder fills storage up to
 * capacity; anything above capacity overflows and is lost. This yields the
 * water actually used from rain and the surplus available for recharge.</p>
 *
 * <p><b>Recommended storage</b>: simulate the same balance with unlimited
 * capacity and take the peak storage occupancy. That is the smallest tank
 * that avoids all overflow — it captures the maximum usable harvest across
 * the year and stays meaningful even when harvest is below demand (unlike a
 * raw sequent-peak swing, which overstates capacity in that case).</p>
 */
public final class StorageCalculator {

    private StorageCalculator() {
    }

    public static StorageResult calculate(
            List<Double> monthlyCollectibleL,
            List<Double> monthlyDemandL,
            double existingStorageCapacityL,
            int storageBufferDays) {

        int n = monthlyCollectibleL.size();
        List<Double> usable = new ArrayList<>(n);
        List<Double> overflow = new ArrayList<>(n);

        double store = 0.0;
        double totalUsed = 0.0;
        double totalOverflow = 0.0;
        double totalDemand = 0.0;

        for (int i = 0; i < n; i++) {
            double collectible = monthlyCollectibleL.get(i);
            double demand = monthlyDemandL.get(i);
            totalDemand += demand;

            store += collectible;
            double used = Math.min(store, demand);
            store -= used;
            double over = Math.max(0.0, store - existingStorageCapacityL);
            store -= over;

            usable.add(round(used, 2));
            overflow.add(round(over, 2));
            totalUsed += used;
            totalOverflow += over;
        }

        double coverage = totalDemand > 0 ? Math.min(100.0, totalUsed / totalDemand * 100.0) : 0.0;

        // Recommended practical storage: buffer up to `storageBufferDays` of
        // demand, but never more than the hydrological peak occupancy. This
        // avoids sizing an uneconomic tank when harvest far exceeds demand
        // (surplus beyond the buffer is directed to recharge instead).
        double peakOccupancy = requiredStorageForFullCapture(monthlyCollectibleL, monthlyDemandL);
        double avgDailyDemand = totalDemand / 365.0;
        double bufferCap = avgDailyDemand * storageBufferDays;
        double required = Math.min(peakOccupancy, bufferCap);

        return new StorageResult(
                round(totalUsed, 2),
                usable,
                overflow,
                round(required, 2),
                round(coverage, 2),
                round(totalOverflow, 2)
        );
    }

    /**
     * Smallest tank capacity that avoids all overflow: simulate the monthly
     * balance with unlimited capacity and return the peak storage occupancy.
     * Always between 0 and the total annual collectible water.
     */
    public static double requiredStorageForFullCapture(List<Double> collectible, List<Double> demand) {
        double store = 0.0;
        double peak = 0.0;
        for (int i = 0; i < collectible.size(); i++) {
            store += collectible.get(i);
            store -= Math.min(store, demand.get(i));
            peak = Math.max(peak, store);
        }
        return peak;
    }

    private static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
