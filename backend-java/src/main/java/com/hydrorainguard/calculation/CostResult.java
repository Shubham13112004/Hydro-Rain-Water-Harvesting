package com.hydrorainguard.calculation;

import java.util.List;

/**
 * Economic analysis (INR). All figures are estimates under stated assumptions;
 * savings are potential, never guaranteed.
 *
 * @param paybackYears null when net annual savings are non-positive (never pays back)
 */
public record CostResult(
        double totalInstallationCostInr,
        List<CostComponent> components,
        double annualMaintenanceInr,
        double annualWaterSavingsL,
        double annualSavingsInr,
        double annualRechargeValueInr,
        double netAnnualSavingsInr,
        Double paybackYears,
        double roiPct,
        boolean economicallyViable,
        double waterTariffPerKl,
        List<Scenario> scenarios,
        List<String> assumptions
) {
}
