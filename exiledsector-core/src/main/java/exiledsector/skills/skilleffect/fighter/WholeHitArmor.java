package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.util.Misc;
import org.lwjgl.util.vector.Vector2f;

final class WholeHitArmor {

    static final String DPS_HIT_STRENGTH_SETTING = "dpsToHitStrengthMult";
    static final String EASY_DAMAGE_TAKEN_SETTING = "easyPlayerDamageTakenMult";
    static final String EASY_DAMAGE_DEALT_SETTING = "easyPlayerDamageDealtMult";
    static final float CORE_CELL_SHARE = 1f / 15f;
    static final float EDGE_CELL_SHARE = 1f / 30f;
    private static final float EDGE_ARMOR_WEIGHT = 0.5f;
    private static final int REACH = 2;
    private static final int SPAN = REACH * 2 + 1;
    private static final int MAX_GROWTH_STEPS = 64;
    private static final int SOLVE_STEPS = 32;
    private static final int PLAYER_SIDE = 0;

    private final float[] armorBeforeHit = new float[SPAN * SPAN];
    private int centreColumn;
    private int centreRow;
    private float typeArmorMult;
    private float typeHullMult;
    private boolean kineticHit;
    private boolean saved;

    void save(ShipAPI fighter, Vector2f hitPoint, DamageAPI damage) {
        saved = false;
        ArmorGridAPI grid = fighter.getArmorGrid();
        if (grid == null || hitPoint == null || damage == null || damage.getType() == null || grid.getCellSize() <= 0f) {
            return;
        }
        float offsetX = hitPoint.x - fighter.getLocation().x;
        float offsetY = hitPoint.y - fighter.getLocation().y;
        double angle = Math.toRadians(90f - fighter.getFacing());
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        centreColumn = grid.getLeftOf() + (int) Math.floor((offsetX * cos - offsetY * sin) / grid.getCellSize());
        centreRow = grid.getBelow() + (int) Math.floor((offsetX * sin + offsetY * cos) / grid.getCellSize());
        float[][] cells = grid.getGrid();
        if (cells == null || centreColumn < 0 || centreColumn >= cells.length || centreRow < 0 || centreRow >= cells[centreColumn].length) {
            return;
        }
        for (int columnStep = -REACH; columnStep <= REACH; columnStep++) {
            for (int rowStep = -REACH; rowStep <= REACH; rowStep++) {
                armorBeforeHit[cellIndex(columnStep, rowStep)] = grid.getArmorValue(centreColumn + columnStep, centreRow + rowStep);
            }
        }
        DamageType type = damage.getType();
        typeArmorMult = type.getArmorMult();
        typeHullMult = type.getHullMult();
        kineticHit = type == DamageType.KINETIC;
        saved = true;
    }

    float wholeHitHull(ShipAPI fighter, DamageAPI damage, Object source, ApplyDamageResultAPI result, float keptFraction) {
        float keptHull = result.getDamageToHull();
        boolean replayable = saved;
        saved = false;
        MutableShipStatsAPI stats = fighter.getMutableStats();
        float armorFactor = typeArmorMult * stats.getArmorDamageTakenMult().getModifiedValue()
                * (kineticHit ? stats.getKineticArmorDamageTakenMult().getModifiedValue() : 1f);
        if (!replayable || armorFactor <= 0f || fighter.getArmorGrid() == null) {
            return keptHull / keptFraction;
        }
        float hullFactor = Math.max(0f, typeHullMult / armorFactor * stats.getHullDamageTakenMult().getModifiedValue());
        float hullDealtMult = damage.getStats() == null ? 1f : Math.max(0f, damage.getStats().getDamageToTargetHullMult().getModifiedValue());
        float hullScale = hullFactor * hullDealtMult;
        float keptAfterReduction = result.getTotalDamageToArmor() + (hullScale > 0f ? keptHull / hullScale : 0f);
        if (keptAfterReduction <= 0f) {
            return keptHull / keptFraction;
        }
        float armor = armorBeforeHit(fighter, stats);
        float strengthPerDamage = damage.isDps() ? dpsStrengthPerDamage(fighter, damage, source) : 1f;
        float keptBeforeReduction = damageBeforeReduction(keptAfterReduction, armor, strengthPerDamage, damage, stats);
        float wholeBeforeReduction = keptBeforeReduction / keptFraction;
        float wholeAfterReduction = wholeBeforeReduction
                * reductionMult(hitStrength(wholeBeforeReduction * strengthPerDamage, damage), armor, stats);
        ArmorGridAPI grid = fighter.getArmorGrid();
        giveBackKeptHit(grid, keptAfterReduction);
        float wholeHull = spreadOverCells(grid, wholeAfterReduction) * hullScale;
        fighter.syncWithArmorGridState();
        return wholeHull;
    }

    private static int cellIndex(int columnStep, int rowStep) {
        return (columnStep + REACH) * SPAN + rowStep + REACH;
    }

    private static boolean inReach(int columnStep, int rowStep) {
        return Math.abs(columnStep) != REACH || Math.abs(rowStep) != REACH;
    }

    private static boolean isCore(int columnStep, int rowStep) {
        return Math.abs(columnStep) < REACH && Math.abs(rowStep) < REACH;
    }

    private static float cellShare(int columnStep, int rowStep) {
        return isCore(columnStep, rowStep) ? CORE_CELL_SHARE : EDGE_CELL_SHARE;
    }

    private float armorBeforeHit(ShipAPI fighter, MutableShipStatsAPI stats) {
        float pooledArmor = 0f;
        for (int columnStep = -REACH; columnStep <= REACH; columnStep++) {
            for (int rowStep = -REACH; rowStep <= REACH; rowStep++) {
                if (inReach(columnStep, rowStep)) {
                    float weight = isCore(columnStep, rowStep) ? 1f : EDGE_ARMOR_WEIGHT;
                    pooledArmor += armorBeforeHit[cellIndex(columnStep, rowStep)] * weight;
                }
            }
        }
        float effectiveArmor = stats.getEffectiveArmorBonus().computeEffective(pooledArmor);
        float minimumArmor = fighter.getArmorGrid().getArmorRating() * stats.getMinArmorFraction().getModifiedValue();
        return Math.max(0f, Math.max(effectiveArmor, minimumArmor));
    }

    private static float dpsStrengthPerDamage(ShipAPI fighter, DamageAPI damage, Object source) {
        float dpsStrengthMult = Global.getSettings().getFloat(DPS_HIT_STRENGTH_SETTING);
        float secondsDealt = damage.getDpsDuration();
        return secondsDealt > 0f ? dpsStrengthMult / (secondsDealt * easyModeMult(fighter, source)) : dpsStrengthMult;
    }

    private static float easyModeMult(ShipAPI fighter, Object source) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || !(engine.isInCampaign() || engine.isInCampaignSim()) || !Misc.isEasy()) {
            return 1f;
        }
        if (fighter.getOriginalOwner() == PLAYER_SIDE) {
            return Global.getSettings().getFloat(EASY_DAMAGE_TAKEN_SETTING);
        }
        return source == engine.getPlayerShip() ? Global.getSettings().getFloat(EASY_DAMAGE_DEALT_SETTING) : 1f;
    }

    private static float hitStrength(float rawStrength, DamageAPI damage) {
        if (damage.getStats() == null) {
            return rawStrength;
        }
        return Math.max(1f, damage.getStats().getHitStrengthBonus().computeEffective(rawStrength));
    }

    private static float reductionMult(float hitStrength, float armor, MutableShipStatsAPI stats) {
        if (armor + hitStrength <= 0f) {
            return 1f;
        }
        return 1f - Math.min(armor / (armor + hitStrength), stats.getMaxArmorDamageReduction().getModifiedValue());
    }

    private static float afterReduction(float beforeReduction, float armor, float strengthPerDamage, DamageAPI damage, MutableShipStatsAPI stats) {
        return beforeReduction * reductionMult(hitStrength(beforeReduction * strengthPerDamage, damage), armor, stats);
    }

    private static float damageBeforeReduction(float afterReduction, float armor, float strengthPerDamage, DamageAPI damage, MutableShipStatsAPI stats) {
        float low = afterReduction;
        float high = afterReduction;
        for (int step = 0; step < MAX_GROWTH_STEPS && afterReduction(high, armor, strengthPerDamage, damage, stats) < afterReduction; step++) {
            low = high;
            high *= 2f;
        }
        for (int step = 0; step < SOLVE_STEPS; step++) {
            float middle = (low + high) * 0.5f;
            if (afterReduction(middle, armor, strengthPerDamage, damage, stats) < afterReduction) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return (low + high) * 0.5f;
    }

    private void giveBackKeptHit(ArmorGridAPI grid, float keptAfterReduction) {
        float fullCell = grid.getMaxArmorInCell();
        for (int columnStep = -REACH; columnStep <= REACH; columnStep++) {
            for (int rowStep = -REACH; rowStep <= REACH; rowStep++) {
                if (!inReach(columnStep, rowStep)) {
                    continue;
                }
                float takenByKeptHit = Math.min(armorBeforeHit[cellIndex(columnStep, rowStep)], keptAfterReduction * cellShare(columnStep, rowStep));
                int column = centreColumn + columnStep;
                int row = centreRow + rowStep;
                grid.setArmorValue(column, row, Math.min(fullCell, grid.getArmorValue(column, row) + takenByKeptHit));
            }
        }
    }

    private float spreadOverCells(ArmorGridAPI grid, float damageAfterReduction) {
        float overflow = 0f;
        for (int columnStep = -REACH; columnStep <= REACH; columnStep++) {
            for (int rowStep = -REACH; rowStep <= REACH; rowStep++) {
                if (!inReach(columnStep, rowStep)) {
                    continue;
                }
                float share = damageAfterReduction * cellShare(columnStep, rowStep);
                int column = centreColumn + columnStep;
                int row = centreRow + rowStep;
                float cellArmor = grid.getArmorValue(column, row);
                overflow += Math.max(0f, share - cellArmor);
                grid.setArmorValue(column, row, Math.max(0f, cellArmor - share));
            }
        }
        return overflow;
    }
}
