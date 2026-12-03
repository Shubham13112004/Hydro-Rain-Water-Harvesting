package com.hydrorainguard.calculation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RunoffCalculatorTest {

    private final CalculationSettings settings = CalculationSettings.defaults();

    private CalculationInput input(double area, double coeff, double rain, List<Double> monthly) {
        return new CalculationInput(area, RoofType.RCC, coeff, rain, monthly,
                4, 135, 50, SoilType.SANDY, null, 15.0, 2000, null);
    }

    @Test
    void theoreticalRunoffFollowsRationalFormula() {
        // 1000 mm x 100 m² x 0.9 = 90,000 L
        RunoffResult r = RunoffCalculator.calculate(input(100, 0.9, 1000, null), settings);
        assertThat(r.theoreticalRunoffL()).isEqualTo(90000.0);
    }

    @Test
    void firstFlushAndFiltrationLossesAreCorrect() {
        RunoffResult r = RunoffCalculator.calculate(input(100, 0.9, 1000, null), settings);
        // first flush = 2 mm x 100 m² x 0.9 x 100 events = 18,000 L
        assertThat(r.firstFlushLossL()).isEqualTo(18000.0);
        // filtration = 5% of (90,000 - 18,000) = 3,600 L
        assertThat(r.filtrationLossL()).isEqualTo(3600.0);
        // collectible = 90,000 - 18,000 - 3,600 = 68,400 L
        assertThat(r.collectibleWaterL()).isEqualTo(68400.0);
    }

    @Test
    void monthlyCollectibleSumsToAnnual() {
        RunoffResult r = RunoffCalculator.calculate(input(100, 0.9, 1000, null), settings);
        double sum = r.monthlyCollectibleL().stream().mapToDouble(Double::doubleValue).sum();
        assertThat(sum).isCloseTo(r.collectibleWaterL(), within(0.5));
        assertThat(r.monthlyCollectibleL()).hasSize(12);
    }

    @Test
    void zeroRainfallProducesZeroRunoff() {
        RunoffResult r = RunoffCalculator.calculate(input(100, 0.9, 0, null), settings);
        assertThat(r.theoreticalRunoffL()).isZero();
        assertThat(r.collectibleWaterL()).isZero();
        assertThat(r.firstFlushLossL()).isZero();
    }

    @Test
    void firstFlushNeverExceedsTheoreticalRunoff() {
        // Tiny rainfall: first-flush formula would exceed gross runoff; must be capped.
        RunoffResult r = RunoffCalculator.calculate(input(100, 0.9, 10, null), settings);
        assertThat(r.firstFlushLossL()).isLessThanOrEqualTo(r.theoreticalRunoffL());
        assertThat(r.collectibleWaterL()).isGreaterThanOrEqualTo(0.0);
    }

    @Test
    void scsCurveNumberKnownValue() {
        // CN=98, P=100 mm -> S=5.1837, Ia=1.0367, Q≈94.04 mm
        assertThat(RunoffCalculator.scsCnRunoffMm(100, 98)).isCloseTo(94.04, within(0.1));
    }

    @Test
    void scsCurveNumberBelowInitialAbstractionIsZero() {
        assertThat(RunoffCalculator.scsCnRunoffMm(1.0, 98)).isZero();
    }

    @Test
    void scsCurveNumber100EqualsRainfall() {
        assertThat(RunoffCalculator.scsCnRunoffMm(50, 100)).isCloseTo(50.0, within(0.001));
    }

    @Test
    void scsCurveNumberInvalidIsZero() {
        assertThat(RunoffCalculator.scsCnRunoffMm(100, 0)).isZero();
        assertThat(RunoffCalculator.scsCnRunoffMm(100, 101)).isZero();
    }

    @Test
    void peakRunoffRateUsesWettestMonth() {
        // Uniform 1000/12 mm/month; peak intensity = (83.33/720)*3 = 0.3472 mm/hr
        // Q = 0.9 * 0.0003472 * 100 = 0.03125 m³/hr
        RunoffResult r = RunoffCalculator.calculate(input(100, 0.9, 1000, null), settings);
        assertThat(r.peakRunoffRateM3Hr()).isCloseTo(0.0312, within(0.001));
    }

    @Test
    void monthlyDataDrivesDistribution() {
        double[] mm = {10, 10, 20, 40, 80, 200, 300, 250, 120, 40, 20, 10};
        List<Double> monthly = java.util.Arrays.stream(mm).boxed().toList();
        RunoffResult r = RunoffCalculator.calculate(input(100, 0.9, 1100, monthly), settings);
        // July (index 6) is the wettest -> highest collectible month
        int july = 6;
        for (int i = 0; i < 12; i++) {
            assertThat(r.monthlyCollectibleL().get(july)).isGreaterThanOrEqualTo(r.monthlyCollectibleL().get(i));
        }
    }
}
