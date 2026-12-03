package com.hydrorainguard.calculation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RechargeCalculatorTest {

    private final CalculationSettings settings = CalculationSettings.defaults();

    private CalculationInput input(SoilType soil, double land, double rain, Double depth) {
        return new CalculationInput(100, RoofType.RCC, 0.9, rain, null,
                4, 135, land, soil, null, depth, 2000, null);
    }

    @Test
    void rechargeIsCappedByRainfallOnOpenLand() {
        // Sandy 25 mm/hr x 50 m² x 960 h = 1,200,000 L capacity,
        // but rain on land = 1000 x 50 = 50,000 L, x 0.7 = 35,000 L cap.
        RechargeResult r = RechargeCalculator.calculate(input(SoilType.SANDY, 50, 1000, 15.0), settings);
        assertThat(r.annualRechargePotentialL()).isEqualTo(35000.0);
        assertThat(r.dailyRechargeL()).isCloseTo(35000.0 / 365, within(0.1));
    }

    @Test
    void rechargeIsCappedByInfiltrationCapacity() {
        // Clay 2.5 mm/hr x 5 m² x 960 h = 12,000 L capacity;
        // rain cap = 10000 x 5 x 0.7 = 35,000 L -> infiltration binds.
        RechargeResult r = RechargeCalculator.calculate(input(SoilType.CLAY, 5, 10000, 15.0), settings);
        assertThat(r.annualRechargePotentialL()).isEqualTo(12000.0);
    }

    @Test
    void feasibilityScoreIsTransparentRuleSum() {
        // depth 15 -> +20; sandy -> +35; land 50 (>20) -> +10; rain 1000 (>700) -> +10 = 75
        RechargeResult r = RechargeCalculator.calculate(input(SoilType.SANDY, 50, 1000, 15.0), settings);
        assertThat(r.rechargeFeasibilityScore()).isEqualTo(75.0);
    }

    @Test
    void unknownDepthOmitsDepthPointsAndLabelsAquifer() {
        RechargeResult r = RechargeCalculator.calculate(input(SoilType.SANDY, 50, 1000, null), settings);
        // 75 - 20 (no depth points) = 55
        assertThat(r.rechargeFeasibilityScore()).isEqualTo(55.0);
        assertThat(r.aquiferType()).contains("Unknown");
    }

    @Test
    void aquiferTypeFollowsDepth() {
        assertThat(RechargeCalculator.calculate(input(SoilType.SANDY, 50, 1000, 5.0), settings).aquiferType())
                .contains("Phreatic");
        assertThat(RechargeCalculator.calculate(input(SoilType.SANDY, 50, 1000, 15.0), settings).aquiferType())
                .contains("Semi-confined");
        assertThat(RechargeCalculator.calculate(input(SoilType.SANDY, 50, 1000, 40.0), settings).aquiferType())
                .contains("Confined");
    }

    @Test
    void measuredInfiltrationOverridesSoilDefault() {
        CalculationInput withMeasured = new CalculationInput(100, RoofType.RCC, 0.9, 1000, null,
                4, 135, 50, SoilType.CLAY, 20.0, 15.0, 2000, null);
        RechargeResult r = RechargeCalculator.calculate(withMeasured, settings);
        assertThat(r.infiltrationRateMmHr()).isEqualTo(20.0);
    }
}
