package com.hydrorainguard.calculation;

/**
 * A named cost/savings scenario for comparison.
 *
 * @param paybackYears null when the scenario never pays back at the modelled tariff
 */
public record Scenario(
        String name,
        String description,
        double installationCostInr,
        double annualSavingsInr,
        Double paybackYears
) {
}
