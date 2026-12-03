package com.hydrorainguard.calculation;

import java.util.List;

/**
 * Household water demand (litres).
 *
 * @param monthlyDemandL 12 values using actual days per month (non-leap year)
 */
public record DemandResult(
        double annualDemandL,
        double dailyDemandL,
        List<Double> monthlyDemandL
) {
}
