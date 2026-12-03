# Calculation Engine — Formula Reference

All authoritative numbers are produced by pure-Java engines in
`backend-java/.../calculation/`. They are deterministic, unit-tested (57 tests), and
**never** influenced by the LLM. Every tunable constant lives in `CalculationSettings`
(defaults shown below) so a deployment can adjust assumptions without editing formulas.

> Unit identity used throughout: **1 mm of rain over 1 m² = 1 litre.**

## 1. Rooftop runoff (Rational / volumetric method — CGWB, 2007)

```
theoretical_runoff_L = annual_rainfall_mm × rooftop_area_m2 × runoff_coefficient
```

Runoff coefficients by roof type (`RoofType`):

| Roof | Coefficient C | SCS Curve Number |
|---|---|---|
| RCC | 0.90 | 98 |
| Metal | 0.85 | 97 |
| Tile | 0.75 | 95 |
| Green | 0.30 | 75 |
| Asphalt | 0.80 | 96 |

**Worked example:** 1000 mm × 100 m² × 0.90 = **90,000 L** theoretical.

### Losses
```
first_flush_L   = first_flush_depth_mm × area × C × rain_events_per_year   (capped at theoretical)
after_flush_L   = theoretical − first_flush
filtration_L    = after_flush × filtration_loss_fraction
collectible_L   = after_flush − filtration
```
Defaults: first-flush depth **2 mm**, **100 events/yr**, filtration loss **5%**.
Example: first flush = 2×100×0.9×100 = 18,000 L; filtration = 5%×72,000 = 3,600 L;
collectible = **68,400 L**. Monthly collectible allocates the total loss in proportion to
monthly gross runoff, so the 12 monthly values sum exactly to the annual figure.

### SCS Curve Number cross-check (USDA-NRCS TR-55, eq. 2-4)
```
S  = 25400/CN − 254          (potential retention, mm)
Ia = 0.2 × S                 (initial abstraction)
Q  = (P − Ia)² / (P − Ia + S)   for P > Ia, else 0      (runoff depth, mm)
```
Applied to **monthly** totals and reported *alongside* the Rational result (never replacing it).
Monthly application is an approximation, which is why both numbers are shown.

### Peak runoff rate
```
peak_intensity_mm_hr = (wettest_month_mm / (30×24)) × peak_intensity_factor   (factor = 3)
peak_Q_m3_hr         = C × (peak_intensity_mm_hr / 1000) × area
```

## 2. Water demand
```
daily_demand_L   = household_members × daily_water_requirement_lpd
monthly_demand_L = daily_demand × days_in_month        (actual days, non-leap year)
annual_demand_L  = Σ monthly = daily_demand × 365
```
Example: 4 × 135 = 540 L/day → **197,100 L/yr**.

## 3. Groundwater recharge potential
```
infiltration_capacity_L = infiltration_rate_mm_hr × open_land_m2 × (rainy_days × hours_per_day)
rainfall_on_land_L      = annual_rainfall_mm × open_land_m2
recharge_potential_L    = min(infiltration_capacity, rainfall_on_land × recharge_efficiency)
```
Defaults: **120 rainy days**, **8 h/day**, efficiency **0.70**. Infiltration defaults by soil
(`SoilType`): sandy 25, gravelly 30, loamy 12.5, silty 6.5, clay 2.5 mm/hr (a measured value overrides).
A transparent 0–100 feasibility score sums depth/soil/space/rainfall points; unknown depth omits
the depth points and is flagged.

## 4. Storage balance & sizing
**Monthly bucket simulation** (uses existing storage): add collectible → meet demand → fill
storage to capacity → overflow is lost. Produces water actually used, monthly usable/overflow
series, surplus available for recharge, and demand coverage %.

**Recommended storage** = `min(peak_storage_occurrence, avg_daily_demand × storage_buffer_days)`.
The peak occupancy (unlimited-capacity simulation) is the smallest tank avoiding all overflow;
the buffer cap (default **45 days**) keeps the tank economic when harvest ≫ demand — surplus
beyond the buffer goes to recharge instead of an oversized tank.

## 5. Recharge recommendations (AHP — Saaty, 1980)
Five criteria with weights derived from a stated pairwise matrix (geometric-mean method),
consistency-checked (**CR ≈ 0.015 ≤ 0.10**):

| Criterion | Weight |
|---|---|
| Harvestable yield | 0.417 |
| Annual rainfall | 0.263 |
| Soil infiltration | 0.160 |
| Open space | 0.098 |
| Groundwater depth | 0.062 |

Each criterion is converted to a 0–1 utility (ramp / trapezoid) so mm are never added to m².
Hard physical filters (e.g. percolation tank needs ≥ 60% of 100 m²) remove impossible options
*before* scoring. Five structures: storage tank, recharge pit, recharge well, percolation tank,
soak pit. Every recommendation carries per-criterion scores, reasons, assumptions and warnings.
**Missing groundwater depth → provisional ranking + explicit warning**, not false confidence.

## 6. Cost & economics (INR)
```
capital = storage_tank_cost + recharge_structure_cost + plumbing
storage_tank_cost = max(tank_minimum, tank_cost_per_litre × recommended_storage_L) + filter_unit
plumbing          = (4 × √roof_area) × plumbing_rate_per_m
annual_savings    = (water_used_L / 1000) × water_tariff_per_kl
recharge_value    = (min(surplus, recharge_potential) / 1000) × tariff × recharge_value_factor
maintenance       = capital × maintenance_fraction
net_annual        = annual_savings + recharge_value − maintenance
payback_years     = capital / net_annual          (NULL if net_annual ≤ 0)
ROI%              = (net_annual × horizon − capital) / capital × 100
```
Defaults: tariff **₹35/kL** (blended avoided cost — municipal ~₹15 vs tanker ₹100–400; override
per assessment), recharge value factor **0.5**, maintenance **2%**, ROI horizon **10 yr**,
plumbing **₹500/m**, tank **₹8/L** (min ₹15,000), filter unit **₹4,000**.
Three scenarios are compared: *Storage only*, *Storage + recharge*, *Low-cost recharge only*.
**All figures are estimates; savings are potential, never guaranteed.**

## Reproducibility
Every stored result records `calculation_version` (currently `1.0.0`) and the assumptions used,
so a result can be traced to the exact engine version and settings that produced it.
