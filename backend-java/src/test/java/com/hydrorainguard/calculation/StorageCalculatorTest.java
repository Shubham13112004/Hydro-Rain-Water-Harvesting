package com.hydrorainguard.calculation;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class StorageCalculatorTest {

    @Test
    void bucketSimulationMeetsDemandFromStorage() {
        // 1000 L arrives in January only; 500 L/month demand; 2000 L tank.
        List<Double> collectible = new java.util.ArrayList<>(Collections.nCopies(12, 0.0));
        collectible.set(0, 1000.0);
        List<Double> demand = Collections.nCopies(12, 500.0);

        StorageResult s = StorageCalculator.calculate(collectible, demand, 2000, 45);
        // Jan uses 500, stores 500; Feb uses the stored 500; rest unmet.
        assertThat(s.storageLimitedWaterL()).isEqualTo(1000.0);
        assertThat(s.monthlyUsableL().get(0)).isEqualTo(500.0);
        assertThat(s.monthlyUsableL().get(1)).isEqualTo(500.0);
        assertThat(s.monthlyUsableL().get(2)).isZero();
        assertThat(s.surplusWaterL()).isZero();
        // Peak occupancy = 500 L (January surplus carried to February).
        assertThat(s.storageRequirementL()).isEqualTo(500.0);
    }

    @Test
    void overflowIsLostWhenStorageIsFull() {
        // 2000 L every month, 500 L demand, 1000 L tank.
        List<Double> collectible = Collections.nCopies(12, 2000.0);
        List<Double> demand = Collections.nCopies(12, 500.0);

        StorageResult s = StorageCalculator.calculate(collectible, demand, 1000, 45);
        assertThat(s.monthlyUsableL().get(0)).isEqualTo(500.0);
        // Each month: 2000 in, 500 used, 1500 stored -> 500 overflows (cap 1000).
        assertThat(s.monthlyOverflowL().get(0)).isEqualTo(500.0);
        assertThat(s.demandCoveragePct()).isEqualTo(100.0);
        assertThat(s.surplusWaterL()).isGreaterThan(0.0);
    }

    @Test
    void coverageIsZeroWhenNoRain() {
        StorageResult s = StorageCalculator.calculate(
                Collections.nCopies(12, 0.0), Collections.nCopies(12, 500.0), 2000, 45);
        assertThat(s.storageLimitedWaterL()).isZero();
        assertThat(s.demandCoveragePct()).isZero();
        assertThat(s.storageRequirementL()).isZero();
    }

    @Test
    void requiredStorageNeverExceedsTotalCollectible() {
        List<Double> collectible = List.of(5000.0, 4000.0, 3000.0, 1000.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1000.0, 2000.0, 4000.0);
        List<Double> demand = Collections.nCopies(12, 1000.0);
        double total = collectible.stream().mapToDouble(Double::doubleValue).sum();
        double required = StorageCalculator.requiredStorageForFullCapture(collectible, demand);
        assertThat(required).isBetween(0.0, total);
    }

    @Test
    void coverageCappedAt100() {
        StorageResult s = StorageCalculator.calculate(
                Collections.nCopies(12, 10000.0), Collections.nCopies(12, 100.0), 100000, 45);
        assertThat(s.demandCoveragePct()).isEqualTo(100.0);
    }
}
