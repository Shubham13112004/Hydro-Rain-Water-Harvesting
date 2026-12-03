package com.hydrorainguard.calculation;

/**
 * One AHP criterion for a structure: the raw physical value, its 0..1
 * suitability utility, and the criterion's AHP weight. Fully auditable.
 */
public record CriterionScore(String name, double raw, double normalised, double weight) {
}
