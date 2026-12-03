package com.hydrorainguard.calculation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class AhpMathTest {

    @Test
    void weightsMatchPublishedReferenceModel() {
        AhpResult ahp = AhpMath.compute();
        assertThat(ahp.weights().get("harvestable_yield")).isCloseTo(0.417, within(0.005));
        assertThat(ahp.weights().get("annual_rainfall")).isCloseTo(0.263, within(0.005));
        assertThat(ahp.weights().get("soil_infiltration")).isCloseTo(0.160, within(0.005));
        assertThat(ahp.weights().get("open_space")).isCloseTo(0.098, within(0.005));
        assertThat(ahp.weights().get("groundwater_depth")).isCloseTo(0.062, within(0.005));
    }

    @Test
    void weightsSumToOne() {
        double sum = AhpMath.compute().weights().values().stream().mapToDouble(Double::doubleValue).sum();
        assertThat(sum).isCloseTo(1.0, within(0.001));
    }

    @Test
    void consistencyRatioIsAcceptable() {
        AhpResult ahp = AhpMath.compute();
        assertThat(ahp.consistencyRatio()).isCloseTo(0.015, within(0.005));
        assertThat(ahp.consistencyRatio()).isLessThanOrEqualTo(0.10);
        assertThat(ahp.consistent()).isTrue();
        assertThat(ahp.lambdaMax()).isCloseTo(5.068, within(0.01));
    }

    @Test
    void pairwiseMatrixIsReciprocal() {
        double[][] m = AhpMath.buildPairwiseMatrix();
        for (int i = 0; i < m.length; i++) {
            assertThat(m[i][i]).isEqualTo(1.0);
            for (int j = 0; j < m.length; j++) {
                assertThat(m[i][j] * m[j][i]).isCloseTo(1.0, within(1e-9));
            }
        }
    }

    @Test
    void rampUtility() {
        assertThat(AhpMath.ramp(0, 10, 20)).isZero();
        assertThat(AhpMath.ramp(15, 10, 20)).isCloseTo(0.5, within(1e-9));
        assertThat(AhpMath.ramp(25, 10, 20)).isEqualTo(1.0);
    }

    @Test
    void trapezoidUtility() {
        // flat top between b and c
        assertThat(AhpMath.trapezoid(10, 1, 4, 15, 30)).isEqualTo(1.0);
        // rising limb
        assertThat(AhpMath.trapezoid(2.5, 1, 4, 15, 30)).isCloseTo(0.5, within(1e-9));
        // outside
        assertThat(AhpMath.trapezoid(0.5, 1, 4, 15, 30)).isZero();
        assertThat(AhpMath.trapezoid(40, 1, 4, 15, 30)).isZero();
    }

    @Test
    void clamp01Bounds() {
        assertThat(AhpMath.clamp01(-1)).isZero();
        assertThat(AhpMath.clamp01(2)).isEqualTo(1.0);
        assertThat(AhpMath.clamp01(0.5)).isEqualTo(0.5);
    }
}
