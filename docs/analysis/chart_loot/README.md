# Chart loot estimates

Models of crafting item rarity in Star Charts, for balancing. They are estimates, not measurements.

- `crafting_rarity_model.js`: the rarity curve in `docs/plans/completed/crafting_rarity_curve.md` against the band shifts it replaced; run
  `node docs/analysis/chart_loot/crafting_rarity_model.js`. It prints the crafting rarity that gives each tier the same average drop rarity as its old
  band shift (the values in `star_chart_tiers.csv`) and writes `crafting_rarity_tiers.csv` (each tier, bands against the curve) and
  `crafting_rarity_sweep.csv` (tier 15 from 0% to 800% increased rarity).
- `rarity_band_model.js`: the band system the rarity curve replaced. Crafting drops under `docs/plans/completed/rarity_drop_bands.md` against the drops before it, with the old
  `chart_materials.csv` amounts and `battle_loot.csv` crafting rows kept in the script and the chart tiers read from the data files; run
  `node docs/analysis/chart_loot/rarity_band_model.js`. It writes `rarity_band_tiers.csv` (totals at the planned rate, Augmentation, Corrupted, the unique band and
  Immutable, common share), `rarity_band_items.csv` (each item at tiers 1, 8 and 15) and `rarity_band_outside.csv` (a 300 DP fight at player level 1 and the level cap
  outside charts).
