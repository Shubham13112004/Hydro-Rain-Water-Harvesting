package com.hydrorainguard.calculation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RecommendationEngineTest {

    private final CalculationEngine engine = new CalculationEngine();

    private CalculationInput input(double land, Double depth) {
        return new CalculationInput(100, RoofType.RCC, 0.9, 1000, null,
                4, 135, land, SoilType.SANDY, null, depth, 2000, null);
    }

    @Test
    void storageTankIsAlwaysRecommendedAndRanksFirst() {
        CalculationOutput out = engine.calculate(input(50, 15.0));
        StructureRecommendation top = out.recommendations().get(0);
        assertThat(top.structureType()).isEqualTo(StructureType.STORAGE_TANK);
        assertThat(top.suitabilityScore()).isEqualTo(100.0);
        assertThat(top.rank()).isEqualTo(1);
    }

    @Test
    void percolationTankFilteredWhenSpaceTooSmall() {
        // 50 m² < 0.6 x 100 m² hard limit -> percolation tank excluded.
        CalculationOutput out = engine.calculate(input(50, 15.0));
        assertThat(out.recommendations())
                .noneMatch(r -> r.structureType().equals(StructureType.PERCOLATION_TANK));
    }

    @Test
    void percolationTankIncludedForLargePlot() {
        CalculationOutput out = engine.calculate(input(300, 15.0));
        assertThat(out.recommendations())
                .anyMatch(r -> r.structureType().equals(StructureType.PERCOLATION_TANK));
    }

    @Test
    void ranksAreSequential() {
        CalculationOutput out = engine.calculate(input(50, 15.0));
        List<StructureRecommendation> recs = out.recommendations();
        for (int i = 0; i < recs.size(); i++) {
            assertThat(recs.get(i).rank()).isEqualTo(i + 1);
            if (i > 0) {
                assertThat(recs.get(i - 1).suitabilityScore())
                        .isGreaterThanOrEqualTo(recs.get(i).suitabilityScore());
            }
        }
    }

    @Test
    void missingGroundwaterDepthProducesProvisionalWarnings() {
        CalculationOutput out = engine.calculate(input(50, null));
        assertThat(out.missingInformation()).anyMatch(s -> s.contains("Groundwater depth"));
        // Depth-dependent structures carry a provisional warning; storage tank does not.
        StructureRecommendation pit = out.recommendations().stream()
                .filter(r -> r.structureType().equals(StructureType.RECHARGE_PIT)).findFirst().orElseThrow();
        assertThat(pit.warnings()).anyMatch(w -> w.contains("Groundwater depth not provided"));
        StructureRecommendation tank = out.recommendations().get(0);
        assertThat(tank.warnings()).noneMatch(w -> w.contains("Groundwater depth not provided"));
    }

    @Test
    void everyRecommendationHasAuditableCriteria() {
        CalculationOutput out = engine.calculate(input(50, 15.0));
        for (StructureRecommendation r : out.recommendations()) {
            assertThat(r.criteria()).hasSize(5);
            assertThat(r.reasons()).isNotEmpty();
            assertThat(r.assumptions()).isNotEmpty();
            assertThat(r.installationCostInr()).isGreaterThan(0.0);
        }
    }

    @Test
    void lowInfiltrationSoilWarnsForRechargeStructures() {
        CalculationInput clay = new CalculationInput(100, RoofType.RCC, 0.9, 1000, null,
                4, 135, 50, SoilType.CLAY, null, 15.0, 2000, null);
        CalculationOutput out = engine.calculate(clay);
        StructureRecommendation pit = out.recommendations().stream()
                .filter(r -> r.structureType().equals(StructureType.RECHARGE_PIT)).findFirst().orElseThrow();
        assertThat(pit.warnings()).anyMatch(w -> w.contains("Low infiltration"));
    }
}
