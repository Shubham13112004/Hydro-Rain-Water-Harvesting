package com.hydrorainguard.calculation;

import java.util.List;
import java.util.Map;

/**
 * Every tunable constant of the calculation engine in one immutable place.
 *
 * <p>Defaults are documented engineering assumptions, not magic numbers
 * scattered through the code. A deployment can override them (e.g. a local
 * water tariff or a different first-flush depth) without touching formulas.
 * All costs are Indian Rupees (INR).</p>
 *
 * @param firstFlushDepthMm        depth of initial runoff discarded per rain event (mm)
 * @param rainEventsPerYear        assumed number of runoff-producing rain events per year
 * @param filtrationLossFraction   fraction of post-first-flush water lost in filtration (0..1)
 * @param rechargeRainyDays        days per year on which recharge is assumed possible
 * @param rechargeHoursPerDay      effective recharge hours per rainy day
 * @param rechargeEfficiency       fraction of rainfall on open land that can infiltrate (0..1)
 * @param peakIntensityFactor      peak intensity = factor x average intensity of wettest month
 * @param defaultWaterTariffPerKl  blended avoided cost of water, INR per 1000 L
 * @param rechargeValueFactor      fraction of tariff used to value recharged groundwater
 * @param maintenanceFraction      annual O&amp;M as a fraction of capital cost
 * @param roiHorizonYears          horizon for the ROI figure (years)
 * @param storageBufferDays        practical dry-period buffer for recommended tank sizing (days)
 * @param plumbingRatePerM         conveyance/plumbing cost, INR per metre of roof perimeter
 * @param tankCostPerLitre         storage tank cost, INR per litre of capacity
 * @param tankMinimumCostInr       minimum storage tank cost (INR)
 * @param filterUnitCostInr        first-flush diverter + filter unit cost (INR)
 * @param structureBaseCostInr     base installation cost per recharge structure type (INR)
 */
public record CalculationSettings(
        double firstFlushDepthMm,
        int rainEventsPerYear,
        double filtrationLossFraction,
        int rechargeRainyDays,
        double rechargeHoursPerDay,
        double rechargeEfficiency,
        double peakIntensityFactor,
        double defaultWaterTariffPerKl,
        double rechargeValueFactor,
        double maintenanceFraction,
        int roiHorizonYears,
        int storageBufferDays,
        double plumbingRatePerM,
        double tankCostPerLitre,
        double tankMinimumCostInr,
        double filterUnitCostInr,
        Map<String, Double> structureBaseCostInr
) {

    /** Non-leap-year days per month, Jan..Dec. */
    public static final int[] DAYS_IN_MONTH = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};

    public static final List<String> MONTH_LABELS = List.of(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec");

    /** Documented default assumptions. */
    public static CalculationSettings defaults() {
        return new CalculationSettings(
                2.0,            // first-flush depth (mm) per event
                100,            // rain events / year
                0.05,           // 5% filtration loss
                120,            // recharge rainy days / year
                8.0,            // recharge hours / rainy day
                0.70,           // 70% infiltration efficiency cap
                3.0,            // peak intensity factor
                35.0,           // blended avoided water cost INR/kL
                0.5,            // recharge valued at half the tariff
                0.02,           // 2% annual maintenance
                10,             // 10-year ROI horizon
                45,             // 45-day practical storage buffer
                500.0,          // INR per metre of plumbing
                8.0,            // INR per litre of tank capacity
                15000.0,        // minimum tank cost
                4000.0,         // first-flush + filter unit
                Map.of(
                        StructureType.RECHARGE_PIT, 15000.0,
                        StructureType.RECHARGE_WELL, 45000.0,
                        StructureType.PERCOLATION_TANK, 80000.0,
                        StructureType.SOAK_PIT, 8000.0
                )
        );
    }

    public double baseCost(String structureType) {
        return structureBaseCostInr.getOrDefault(structureType, 20000.0);
    }
}
