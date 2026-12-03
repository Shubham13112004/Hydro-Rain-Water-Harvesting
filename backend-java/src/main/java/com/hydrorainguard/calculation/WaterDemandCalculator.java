package com.hydrorainguard.calculation;

import java.util.ArrayList;
import java.util.List;

/**
 * Household water demand. Annual demand uses actual days per month
 * (non-leap year), so monthly and annual figures always agree.
 */
public final class WaterDemandCalculator {

    private WaterDemandCalculator() {
    }

    public static DemandResult calculate(CalculationInput input) {
        double daily = input.householdMembers() * input.dailyWaterRequirementLpd();
        List<Double> monthly = new ArrayList<>(12);
        double annual = 0.0;
        for (int days : CalculationSettings.DAYS_IN_MONTH) {
            double m = daily * days;
            monthly.add(round(m, 2));
            annual += m;
        }
        return new DemandResult(round(annual, 2), round(daily, 2), monthly);
    }

    private static double round(double v, int places) {
        double f = Math.pow(10, places);
        return Math.round(v * f) / f;
    }
}
