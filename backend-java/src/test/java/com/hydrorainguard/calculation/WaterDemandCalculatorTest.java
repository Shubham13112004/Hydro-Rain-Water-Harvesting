package com.hydrorainguard.calculation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class WaterDemandCalculatorTest {

    private CalculationInput input(int people, double lpd) {
        return new CalculationInput(100, RoofType.RCC, 0.9, 1000, null,
                people, lpd, 50, SoilType.SANDY, null, 15.0, 2000, null);
    }

    @Test
    void annualDemandUses365Days() {
        // 4 people x 135 L/day x 365 = 197,100 L
        DemandResult d = WaterDemandCalculator.calculate(input(4, 135));
        assertThat(d.annualDemandL()).isEqualTo(197100.0);
        assertThat(d.dailyDemandL()).isEqualTo(540.0);
    }

    @Test
    void monthlyDemandUsesActualDaysPerMonth() {
        DemandResult d = WaterDemandCalculator.calculate(input(4, 135));
        assertThat(d.monthlyDemandL().get(0)).isEqualTo(540.0 * 31); // January
        assertThat(d.monthlyDemandL().get(1)).isEqualTo(540.0 * 28); // February
        assertThat(d.monthlyDemandL()).hasSize(12);
    }

    @Test
    void monthlyDemandSumsToAnnual() {
        DemandResult d = WaterDemandCalculator.calculate(input(5, 150));
        double sum = d.monthlyDemandL().stream().mapToDouble(Double::doubleValue).sum();
        assertThat(sum).isCloseTo(d.annualDemandL(), within(0.5));
    }
}
