package com.hydrorainguard.calculation;

/**
 * Groundwater recharge potential (litres) from open land infiltration.
 * This is a planning estimate, capped by rainfall on the open area.
 */
public record RechargeResult(
        double annualRechargePotentialL,
        double dailyRechargeL,
        double infiltrationRateMmHr,
        double rechargeFeasibilityScore,
        String aquiferType
) {
}
