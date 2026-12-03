package com.hydrorainguard.calculation;

import java.util.List;

/**
 * Monthly storage-balance results.
 *
 * <p>A simple bucket simulation routes collectible water through existing
 * storage each month: demand is met first, the remainder fills storage up to
 * capacity, and anything beyond capacity overflows (is lost). The
 * {@code storageRequirementL} is the peak storage occupancy with unlimited
 * capacity: the smallest tank that avoids all overflow and captures the
 * maximum usable harvest across the year.</p>
 *
 * @param storageLimitedWaterL water actually used from rain over the year (L)
 * @param monthlyUsableL       12 values, litres of demand met from rain each month
 * @param monthlyOverflowL     12 values, litres lost to overflow each month
 * @param storageRequirementL  recommended storage: peak occupancy, no overflow (L)
 * @param demandCoveragePct    percentage of annual demand met from rain (0..100)
 * @param surplusWaterL        total annual overflow available for recharge (L)
 */
public record StorageResult(
        double storageLimitedWaterL,
        List<Double> monthlyUsableL,
        List<Double> monthlyOverflowL,
        double storageRequirementL,
        double demandCoveragePct,
        double surplusWaterL
) {
}
