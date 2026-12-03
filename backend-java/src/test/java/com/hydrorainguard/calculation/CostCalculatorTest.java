package com.hydrorainguard.calculation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CostCalculatorTest {

    private final CalculationEngine engine = new CalculationEngine();

    private CalculationInput input(double rain, Double tariff) {
        return new CalculationInput(100, RoofType.RCC, 0.9, rain, null,
                4, 135, 50, SoilType.SANDY, null, 15.0, 2000, tariff);
    }

    @Test
    void totalCostEqualsSumOfComponents() {
        CostResult cost = engine.calculate(input(1000, null)).cost();
        double sum = cost.components().stream().mapToDouble(CostComponent::amountInr).sum();
        assertThat(cost.totalInstallationCostInr()).isCloseTo(sum, within(0.5));
        assertThat(cost.components()).isNotEmpty();
    }

    @Test
    void annualSavingsFollowTariffAndUsedWater() {
        CalculationOutput out = engine.calculate(input(1000, 50.0));
        double expected = out.storage().storageLimitedWaterL() / 1000.0 * 50.0;
        assertThat(out.cost().annualSavingsInr()).isCloseTo(expected, within(1.0));
        assertThat(out.cost().waterTariffPerKl()).isEqualTo(50.0);
    }

    @Test
    void defaultTariffUsedWhenNotOverridden() {
        CostResult cost = engine.calculate(input(1000, null)).cost();
        assertThat(cost.waterTariffPerKl()).isEqualTo(CalculationSettings.defaults().defaultWaterTariffPerKl());
    }

    @Test
    void zeroRainfallNeverPaysBack() {
        CostResult cost = engine.calculate(input(0, null)).cost();
        assertThat(cost.annualSavingsInr()).isZero();
        assertThat(cost.paybackYears()).isNull();
        assertThat(cost.economicallyViable()).isFalse();
    }

    @Test
    void highTariffCanMakeSystemViable() {
        // Large roof, good rain, expensive tanker water -> positive net savings.
        CalculationInput big = new CalculationInput(500, RoofType.RCC, 0.9, 1500, null,
                4, 135, 100, SoilType.SANDY, null, 15.0, 5000, 200.0);
        CostResult cost = engine.calculate(big).cost();
        assertThat(cost.netAnnualSavingsInr()).isGreaterThan(0.0);
        assertThat(cost.paybackYears()).isNotNull();
    }

    @Test
    void threeScenariosAreCompared() {
        CostResult cost = engine.calculate(input(1000, null)).cost();
        assertThat(cost.scenarios()).hasSize(3);
        assertThat(cost.scenarios()).extracting(Scenario::name)
                .contains("Storage only", "Storage + recharge (recommended)", "Low-cost recharge only");
    }

    @Test
    void maintenanceIsFractionOfCapital() {
        CostResult cost = engine.calculate(input(1000, null)).cost();
        double expected = cost.totalInstallationCostInr() * CalculationSettings.defaults().maintenanceFraction();
        assertThat(cost.annualMaintenanceInr()).isCloseTo(expected, within(1.0));
    }

    @Test
    void assumptionsAreStated() {
        CostResult cost = engine.calculate(input(1000, null)).cost();
        assertThat(cost.assumptions()).isNotEmpty();
        assertThat(cost.assumptions()).anyMatch(a -> a.contains("estimates"));
    }
}
