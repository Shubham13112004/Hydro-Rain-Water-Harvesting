package com.hydrorainguard.calculation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CalculationEngineTest {

    private final CalculationEngine engine = new CalculationEngine();

    private CalculationInput valid() {
        return new CalculationInput(100, RoofType.RCC, 0.9, 1000, null,
                4, 135, 50, SoilType.SANDY, null, 15.0, 2000, null);
    }

    @Test
    void producesCompleteOutput() {
        CalculationOutput out = engine.calculate(valid());
        assertThat(out.runoff()).isNotNull();
        assertThat(out.demand()).isNotNull();
        assertThat(out.recharge()).isNotNull();
        assertThat(out.storage()).isNotNull();
        assertThat(out.cost()).isNotNull();
        assertThat(out.recommendations()).isNotEmpty();
        assertThat(out.ahp().consistent()).isTrue();
        assertThat(out.calculationVersion()).isEqualTo("1.0.0");
    }

    @Test
    void rejectsInvalidRooftopArea() {
        assertThatThrownBy(() -> new CalculationInput(0, RoofType.RCC, 0.9, 1000, null,
                4, 135, 50, SoilType.SANDY, null, 15.0, 2000, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidRunoffCoefficient() {
        assertThatThrownBy(() -> new CalculationInput(100, RoofType.RCC, 1.5, 1000, null,
                4, 135, 50, SoilType.SANDY, null, 15.0, 2000, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CalculationInput(100, RoofType.RCC, 0, 1000, null,
                4, 135, 50, SoilType.SANDY, null, 15.0, 2000, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidHouseholdMembers() {
        assertThatThrownBy(() -> new CalculationInput(100, RoofType.RCC, 0.9, 1000, null,
                0, 135, 50, SoilType.SANDY, null, 15.0, 2000, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNegativeRainfall() {
        assertThatThrownBy(() -> new CalculationInput(100, RoofType.RCC, 0.9, -5, null,
                4, 135, 50, SoilType.SANDY, null, 15.0, 2000, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsWrongMonthlySeriesLength() {
        assertThatThrownBy(() -> new CalculationInput(100, RoofType.RCC, 0.9, 1000,
                java.util.List.of(1.0, 2.0), 4, 135, 50, SoilType.SANDY, null, 15.0, 2000, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void missingDepthAndMonthlyDataAreReported() {
        CalculationOutput out = engine.calculate(valid());
        assertThat(out.missingInformation()).anyMatch(s -> s.contains("Monthly rainfall"));
        CalculationInput noDepth = new CalculationInput(100, RoofType.RCC, 0.9, 1000, null,
                4, 135, 50, SoilType.SANDY, null, null, 2000, null);
        assertThat(engine.calculate(noDepth).missingInformation())
                .anyMatch(s -> s.contains("Groundwater depth"));
    }

    @Test
    void zeroRainfallGivesZeroCoverageAndNoPayback() {
        CalculationInput dry = new CalculationInput(100, RoofType.RCC, 0.9, 0, null,
                4, 135, 50, SoilType.SANDY, null, 15.0, 2000, null);
        CalculationOutput out = engine.calculate(dry);
        assertThat(out.storage().demandCoveragePct()).isZero();
        assertThat(out.cost().paybackYears()).isNull();
    }

    @Test
    void goodRainfallCoversSomeDemand() {
        CalculationOutput out = engine.calculate(valid());
        assertThat(out.storage().demandCoveragePct()).isGreaterThan(0.0);
        assertThat(out.runoff().collectibleWaterL()).isGreaterThan(0.0);
    }

    @Test
    void globalAssumptionsDocumentTheModel() {
        CalculationOutput out = engine.calculate(valid());
        assertThat(out.assumptions()).anyMatch(a -> a.contains("First-flush"));
        assertThat(out.assumptions()).anyMatch(a -> a.contains("Rational"));
    }
}
