package exiledsector.skills.npc.combat;

import com.fs.starfarer.api.characters.AfterShipCreationSkillEffect;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI.SkillLevelAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.characters.ShipSkillEffect;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.npc.combat.PaperAim;
import exiledsector.npc.combat.PaperBonus;
import exiledsector.npc.combat.PaperDamageType;
import exiledsector.npc.combat.PaperHullSize;
import exiledsector.npc.combat.PaperRules;
import exiledsector.npc.combat.PaperShip;
import exiledsector.npc.combat.PaperWeapon;
import exiledsector.npc.combat.PaperWeaponType;
import exiledsector.npc.combat.PaperWing;
import exiledsector.skills.InstalledHullMods;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.testkit.TestStats;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

public final class PaperStatSheet {

    public static final float FLUX_PER_CAPACITOR = 200f;
    public static final float DISSIPATION_PER_VENT = 10f;
    private static final String CAPACITOR_MOD_ID = "flux_capacitors";
    private static final String VENT_MOD_ID = "flux_vents";
    private static final String SHIP_EFFECT_TYPE = "SHIP";
    private static final String FIXED_RANGE_TAG = "fixed_range";
    private static final String OMNI_SHIELD = "OMNI";
    private static final float PERCENT = 100f;
    private static final String SHIELD_SHUNT = "shield_shunt";
    private static final String MAKESHIFT_SHIELD = "frontshield";
    private static final String HIGH_SCATTER_AMP = "high_scatter_amp";
    private static final String ENERGY_BOLT_COHERER = "coherer";
    private static final String BALLISTIC_RANGEFINDER = "ballistic_rangefinder";
    private static final String POINT_DEFENSE_INTEGRATION = "pointdefenseai";
    private static final String AUTOMATED = "automated";
    private static final float MAKESHIFT_SHIELD_ARC = 90f;
    private static final float MAKESHIFT_SHIELD_EFFICIENCY = 1.2f;
    private static final float MAKESHIFT_SHIELD_UPKEEP = 0.5f;
    private static final float SCATTER_RANGE_THRESHOLD = 200f;
    private static final float SCATTER_RANGE_MULT = 0.5f;
    private static final float COHERER_CREWED_RANGE = 100f;
    private static final float COHERER_AUTOMATED_RANGE = 200f;
    private static final float RANGEFINDER_HYBRID_MULT = 2f;
    private static final float RANGEFINDER_HYBRID_MIN_BONUS = 100f;
    private static final Map<String, Rangefinder> RANGEFINDER_BY_LARGEST_SLOT = Map.of(
            "SMALL", new Rangefinder(100f, 0f, 800f),
            "MEDIUM", new Rangefinder(100f, 0f, 800f),
            "LARGE", new Rangefinder(200f, 100f, 900f));
    public static final String CRITICAL_STAT_PREFIX = "critical_";
    public static final Set<String> MODELLED_STATS = Set.of(
            "getArmorBonus", "getArmorDamageTakenMult", "getBallisticAmmoBonus", "getBallisticAmmoRegenMult", "getBallisticRoFMult",
            "getBallisticWeaponDamageMult", "getBallisticWeaponFluxCostMod", "getBallisticWeaponRangeBonus", "getBeamDamageTakenMult",
            "getBeamPDWeaponRangeBonus", "getBeamShieldDamageTakenMult", "getBeamWeaponDamageMult", "getBeamWeaponFluxCostMult",
            "getBeamWeaponRangeBonus", "getDamageToCapital", "getDamageToCruisers", "getDamageToDestroyers", "getDamageToFighters",
            "getDamageToFrigates", "getDamageToMissiles", "getDamageToTargetHullMult", "getDamageToTargetShieldsMult", "getEffectiveArmorBonus",
            "getEnergyAmmoBonus", "getEnergyAmmoRegenMult", "getEnergyDamageTakenMult", "getEnergyRoFMult", "getEnergyShieldDamageTakenMult",
            "getEnergyWeaponDamageMult", "getEnergyWeaponFluxCostMod", "getEnergyWeaponRangeBonus", "getFighterRefitTimeMult", "getFighterWingRange",
            "getFluxCapacity", "getFluxDissipation", "getFragmentationDamageTakenMult", "getFragmentationShieldDamageTakenMult",
            "getHardFluxDissipationFraction", "getHighExplosiveDamageTakenMult", "getHighExplosiveShieldDamageTakenMult", "getHitStrengthBonus",
            "getHullBonus", "getHullDamageTakenMult", "getKineticArmorDamageTakenMult", "getKineticDamageTakenMult",
            "getKineticShieldDamageTakenMult", "getMaxArmorDamageReduction", "getMaxSpeed", "getMinArmorFraction", "getMissileAmmoBonus",
            "getMissileAmmoRegenMult", "getMissileDamageTakenMult", "getMissileHealthBonus", "getMissileMaxSpeedBonus", "getMissileRoFMult",
            "getMissileShieldDamageTakenMult", "getMissileWeaponDamageMult", "getMissileWeaponFluxCostMod", "getMissileWeaponRangeBonus",
            "getNonBeamPDWeaponRangeBonus", "getNumFighterBays", "getOverloadTimeMod", "getPhaseCloakActivationCostBonus",
            "getPhaseCloakCooldownBonus", "getPhaseCloakUpkeepCostBonus", "getProjectileDamageTakenMult", "getProjectileShieldDamageTakenMult",
            "getShieldAbsorptionMult", "getShieldArcBonus", "getShieldDamageTakenMult", "getShieldSoftFluxConversion", "getShieldUpkeepMult",
            "getVentRateMult", "getWeaponRangeMultPastThreshold", "getWeaponRangeThreshold", "getZeroFluxMinimumFluxLevel", "getZeroFluxSpeedBoost");

    public record Options(boolean tree, Map<String, Float> captainSkills) {
    }

    private enum ShieldChange {
        NONE,
        REMOVED,
        MAKESHIFT
    }

    private record Rangefinder(float smallBonus, float mediumBonus, float maxRange) {

        static final Rangefinder NONE = new Rangefinder(0f, 0f, 0f);
    }

    private record AfterCreation(ShieldChange shieldChange, boolean beamsScattered, float energyBoltRange, Rangefinder rangefinder,
                                 boolean smallWeaponsPointDefense) {

        static final AfterCreation NONE = new AfterCreation(ShieldChange.NONE, false, 0f, Rangefinder.NONE, false);
    }

    private final VanillaCombatData data;
    private final VanillaHullModEffects hullModEffects;
    private final Set<String> failedEffects = new TreeSet<>();

    public PaperStatSheet(VanillaCombatData data, VanillaHullModEffects hullModEffects) {
        this.data = data;
        this.hullModEffects = hullModEffects;
    }

    public static boolean modelled(String statName) {
        return MODELLED_STATS.contains(statName) || statName.startsWith(CRITICAL_STAT_PREFIX);
    }

    public Set<String> failedEffects() {
        return failedEffects;
    }

    public PaperShip snapshot(FleetMemberAPI member, String name, Options options) {
        ShipVariantAPI variant = member.getVariant();
        VanillaCombatData.HullRow hull = data.hull(variant.getHullSpec().getHullId());
        MutableShipStatsAPI stats = stats(member, options);
        return ship(name, hull, stats, weaponIds(variant, hull), wingIds(variant, hull, stats), afterCreation(variant, hull));
    }

    private AfterCreation afterCreation(ShipVariantAPI variant, VanillaCombatData.HullRow hull) {
        ShieldChange shieldChange = ShieldChange.NONE;
        boolean beamsScattered = false;
        float energyBoltRange = 0f;
        Rangefinder rangefinder = Rangefinder.NONE;
        boolean smallWeaponsPointDefense = false;
        for (String hullModId : hullModsInOrder(variant, hull)) {
            if (SkillTreeHullMod.ID.equals(hullModId) || variant.hasTag(InstalledHullMods.tag(hullModId))) {
                continue;
            }
            switch (hullModId) {
                case SHIELD_SHUNT -> shieldChange = ShieldChange.REMOVED;
                case MAKESHIFT_SHIELD -> {
                    boolean shielded = shieldChange == ShieldChange.MAKESHIFT || hull.shielded() && shieldChange != ShieldChange.REMOVED;
                    if (!shielded) {
                        shieldChange = ShieldChange.MAKESHIFT;
                    }
                }
                case HIGH_SCATTER_AMP -> beamsScattered = true;
                case ENERGY_BOLT_COHERER -> energyBoltRange = automated(variant, hull) ? COHERER_AUTOMATED_RANGE : COHERER_CREWED_RANGE;
                case BALLISTIC_RANGEFINDER -> rangefinder = RANGEFINDER_BY_LARGEST_SLOT.getOrDefault(hull.largestBallisticSlot(), Rangefinder.NONE);
                case POINT_DEFENSE_INTEGRATION -> smallWeaponsPointDefense = variant.getSMods().contains(hullModId);
                default -> {
                    if (actsAfterShipCreation(hullModEffects.effect(hullModId))) {
                        failedEffects.add("hullmod:" + hullModId + " (after ship creation part left out)");
                    }
                }
            }
        }
        return new AfterCreation(shieldChange, beamsScattered, energyBoltRange, rangefinder, smallWeaponsPointDefense);
    }

    private static boolean automated(ShipVariantAPI variant, VanillaCombatData.HullRow hull) {
        return variant.hasHullMod(AUTOMATED) || hull.builtInMods().contains(AUTOMATED);
    }

    private static boolean actsAfterShipCreation(HullModEffect effect) {
        if (effect == null) {
            return false;
        }
        try {
            return effect.getClass().getMethod("applyEffectsAfterShipCreation", ShipAPI.class, String.class).getDeclaringClass() != BaseHullMod.class;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    public MutableShipStatsAPI stats(FleetMemberAPI member, Options options) {
        ShipVariantAPI variant = member.getVariant();
        VanillaCombatData.HullRow hull = data.hull(variant.getHullSpec().getHullId());
        HullSize hullSize = HullSize.valueOf(hull.size());
        MutableShipStatsAPI stats = baseStats(hull, member, variant);
        for (String hullModId : hullModsInOrder(variant, hull)) {
            applyHullMod(stats, hullSize, variant, hullModId, options.tree());
        }
        Map<String, Float> skills = options.captainSkills() != null ? options.captainSkills() : captainSkills(member);
        skills.forEach((skillId, level) -> applySkill(stats, hullSize, skillId, level));
        stats.getFluxCapacity().modifyFlat(CAPACITOR_MOD_ID, variant.getNumFluxCapacitors() * FLUX_PER_CAPACITOR);
        stats.getFluxDissipation().modifyFlat(VENT_MOD_ID, variant.getNumFluxVents() * DISSIPATION_PER_VENT);
        return stats;
    }

    public static Map<String, Float> captainSkills(FleetMemberAPI member) {
        Map<String, Float> skills = new LinkedHashMap<>();
        PersonAPI captain = member.getCaptain();
        if (captain == null || captain.getStats() == null) {
            return skills;
        }
        for (SkillLevelAPI skillLevel : captain.getStats().getSkillsCopy()) {
            if (skillLevel.getSkill() != null && skillLevel.getLevel() > 0f) {
                skills.put(skillLevel.getSkill().getId(), skillLevel.getLevel());
            }
        }
        return skills;
    }

    private MutableShipStatsAPI baseStats(VanillaCombatData.HullRow hull, FleetMemberAPI member, ShipVariantAPI variant) {
        MutableShipStatsAPI stats = TestStats.unrecorded();
        when(stats.getFleetMember()).thenReturn(member);
        when(stats.getVariant()).thenReturn(variant);
        stats.getFluxCapacity().setBaseValue(hull.maxFlux());
        stats.getFluxDissipation().setBaseValue(hull.dissipation());
        stats.getMaxSpeed().setBaseValue(hull.maxSpeed());
        stats.getZeroFluxSpeedBoost().setBaseValue(PaperRules.ZERO_FLUX_SPEED_BOOST);
        stats.getMaxArmorDamageReduction().setBaseValue(PaperRules.MAX_ARMOUR_DAMAGE_REDUCTION);
        stats.getMinArmorFraction().setBaseValue(PaperRules.MIN_ARMOUR_FRACTION);
        stats.getNumFighterBays().setBaseValue(hull.fighterBays());
        stats.getWeaponRangeMultPastThreshold().setBaseValue(1f);
        for (MutableStat damageTo : List.of(stats.getDamageToFighters(), stats.getDamageToMissiles(), stats.getDamageToFrigates(),
                stats.getDamageToDestroyers(), stats.getDamageToCruisers(), stats.getDamageToCapital())) {
            damageTo.setBaseValue(1f);
        }
        return stats;
    }

    private static Set<String> hullModsInOrder(ShipVariantAPI variant, VanillaCombatData.HullRow hull) {
        Set<String> hullModIds = new LinkedHashSet<>(hull.builtInMods());
        hullModIds.addAll(variant.getHullMods());
        hullModIds.addAll(variant.getPermaMods());
        return hullModIds;
    }

    private void applyHullMod(MutableShipStatsAPI stats, HullSize hullSize, ShipVariantAPI variant, String hullModId, boolean tree) {
        if (SkillTreeHullMod.ID.equals(hullModId)) {
            if (tree) {
                guarded("tree", () -> new SkillTreeHullMod().applyEffectsBeforeShipCreation(hullSize, stats, hullModId));
            }
            return;
        }
        if (variant.hasTag(InstalledHullMods.tag(hullModId))) {
            return;
        }
        HullModEffect effect = hullModEffects.effect(hullModId);
        if (effect == null) {
            failedEffects.add("hullmod:" + hullModId + " (no effect)");
            return;
        }
        guarded("hullmod:" + hullModId, () -> effect.applyEffectsBeforeShipCreation(hullSize, stats, hullModId));
    }

    private void applySkill(MutableShipStatsAPI stats, HullSize hullSize, String skillId, float level) {
        int effectIndex = 0;
        for (VanillaCombatData.SkillEffectRow row : data.skillEffects(skillId)) {
            String effectId = skillId + "_ship_" + effectIndex++;
            if (!SHIP_EFFECT_TYPE.equals(row.type()) || row.requiredLevel() > level) {
                continue;
            }
            guarded("skill:" + row.script(), () -> {
                Object effect = Class.forName(row.script()).getDeclaredConstructor().newInstance();
                if (effect instanceof ShipSkillEffect shipEffect) {
                    shipEffect.apply(stats, hullSize, effectId, level);
                }
                if (effect instanceof AfterShipCreationSkillEffect) {
                    failedEffects.add("skill:" + row.script() + " (after ship creation part left out)");
                }
            });
        }
    }

    private void guarded(String label, ThrowingAction action) {
        try {
            action.run();
        } catch (Exception | LinkageError e) {
            failedEffects.add(label + " (" + e.getClass().getSimpleName() + ")");
        }
    }

    private interface ThrowingAction {
        void run() throws Exception;
    }

    private static List<String> weaponIds(ShipVariantAPI variant, VanillaCombatData.HullRow hull) {
        List<String> weaponIds = new ArrayList<>();
        Set<String> fittedSlots = new LinkedHashSet<>(variant.getFittedWeaponSlots());
        for (String slotId : fittedSlots) {
            String weaponId = variant.getWeaponId(slotId);
            if (weaponId != null) {
                weaponIds.add(weaponId);
            }
        }
        hull.builtInWeapons().forEach((slotId, weaponId) -> {
            if (!fittedSlots.contains(slotId)) {
                weaponIds.add(weaponId);
            }
        });
        return weaponIds;
    }

    private static List<String> wingIds(ShipVariantAPI variant, VanillaCombatData.HullRow hull, MutableShipStatsAPI stats) {
        List<String> wingIds = new ArrayList<>(hull.builtInWings());
        for (String wingId : variant.getWings()) {
            if (wingId != null && !wingId.isEmpty()) {
                wingIds.add(wingId);
            }
        }
        int bays = Math.round(stats.getNumFighterBays().getModifiedValue());
        return wingIds.subList(0, Math.max(0, Math.min(bays, wingIds.size())));
    }

    private PaperShip ship(String name, VanillaCombatData.HullRow hull, MutableShipStatsAPI stats, List<String> weaponIds, List<String> wingIds,
                           AfterCreation afterCreation) {
        PaperShip.Structure structure = new PaperShip.Structure(stats.getHullBonus().computeEffective(hull.hitpoints()),
                stats.getArmorBonus().computeEffective(hull.armour()), new PaperShip.ArmourShape(hull.spriteWidth(), hull.spriteHeight(), hull.centerX(),
                hull.centerY()), bonus(stats.getEffectiveArmorBonus()), stats.getMinArmorFraction().getModifiedValue(),
                stats.getMaxArmorDamageReduction().getModifiedValue());
        PaperShip.Taken taken = new PaperShip.Taken(value(stats.getShieldDamageTakenMult()), value(stats.getArmorDamageTakenMult()),
                value(stats.getKineticArmorDamageTakenMult()), value(stats.getHullDamageTakenMult()),
                new PaperShip.SourceTaken(value(stats.getBeamDamageTakenMult()), value(stats.getMissileDamageTakenMult()),
                        value(stats.getProjectileDamageTakenMult()), value(stats.getKineticDamageTakenMult()),
                        value(stats.getHighExplosiveDamageTakenMult()), value(stats.getFragmentationDamageTakenMult()),
                        value(stats.getEnergyDamageTakenMult())),
                new PaperShip.SourceTaken(value(stats.getBeamShieldDamageTakenMult()), value(stats.getMissileShieldDamageTakenMult()),
                        value(stats.getProjectileShieldDamageTakenMult()), value(stats.getKineticShieldDamageTakenMult()),
                        value(stats.getHighExplosiveShieldDamageTakenMult()), value(stats.getFragmentationShieldDamageTakenMult()),
                        value(stats.getEnergyShieldDamageTakenMult())));
        PaperShip.Dealt dealt = new PaperShip.Dealt(value(stats.getDamageToFighters()), value(stats.getDamageToFrigates()),
                value(stats.getDamageToDestroyers()), value(stats.getDamageToCruisers()), value(stats.getDamageToCapital()),
                value(stats.getDamageToMissiles()), value(stats.getDamageToTargetShieldsMult()), value(stats.getDamageToTargetHullMult()),
                bonus(stats.getHitStrengthBonus()), afterCreation.beamsScattered());
        PaperShip.Flux flux = new PaperShip.Flux(value(stats.getFluxCapacity()), value(stats.getFluxDissipation()),
                value(stats.getHardFluxDissipationFraction()), value(stats.getVentRateMult()), bonus(stats.getOverloadTimeMod()));
        PaperShip.Shield shield = switch (afterCreation.shieldChange()) {
            case REMOVED -> null;
            case MAKESHIFT -> new PaperShip.Shield(false, MAKESHIFT_SHIELD_ARC, MAKESHIFT_SHIELD_EFFICIENCY * value(stats.getShieldAbsorptionMult()),
                    MAKESHIFT_SHIELD_UPKEEP * hull.dissipation() * value(stats.getShieldUpkeepMult()), value(stats.getShieldSoftFluxConversion()));
            case NONE -> hull.shielded() ? new PaperShip.Shield(OMNI_SHIELD.equals(hull.shieldType()),
                    Math.min(360f, stats.getShieldArcBonus().computeEffective(hull.shieldArc())),
                    hull.shieldEfficiency() * value(stats.getShieldAbsorptionMult()),
                    hull.shieldUpkeep() * hull.dissipation() * value(stats.getShieldUpkeepMult()), value(stats.getShieldSoftFluxConversion())) : null;
        };
        PaperShip.Phase phase = hull.phase() ? new PaperShip.Phase(
                stats.getPhaseCloakActivationCostBonus().computeEffective(hull.phaseCost() * hull.maxFlux()),
                stats.getPhaseCloakUpkeepCostBonus().computeEffective(hull.phaseUpkeep() * hull.maxFlux()),
                stats.getPhaseCloakCooldownBonus().computeEffective(PaperRules.PHASE_COOLDOWN_SECONDS),
                1f + (PaperRules.PHASE_TIME_MULT - 1f) * stats.getDynamic().getValue(Stats.PHASE_TIME_BONUS_MULT)) : null;
        PaperShip.Mobility mobility = new PaperShip.Mobility(value(stats.getMaxSpeed()), value(stats.getZeroFluxSpeedBoost()),
                value(stats.getZeroFluxMinimumFluxLevel()));
        List<PaperWeapon> weapons = new ArrayList<>();
        for (String weaponId : weaponIds) {
            VanillaCombatData.WeaponRow row = data.weapon(weaponId);
            if (row != null && !row.hints().contains("SYSTEM")) {
                weapons.add(weapon(row, stats, afterCreation));
            }
        }
        List<PaperWing> wings = new ArrayList<>();
        for (String wingId : wingIds) {
            PaperWing wing = wing(wingId, stats);
            if (wing != null) {
                wings.add(wing);
            }
        }
        boolean fighter = "FIGHTER".equals(hull.size());
        return new PaperShip(name, hull.hullId(), PaperHullSize.valueOf(hull.size()), fighter ? 0f : hull.deploymentPoints(), structure, taken,
                dealt, flux, shield, phase, mobility, weapons, wings);
    }

    public PaperWeapon probeWeapon(String weaponId, MutableShipStatsAPI stats) {
        VanillaCombatData.WeaponRow row = data.weapon(weaponId);
        return row == null ? null : weapon(row, stats, AfterCreation.NONE);
    }

    public PaperWing probeWing(String wingId, MutableShipStatsAPI carrierStats) {
        return wing(wingId, carrierStats);
    }

    private PaperWing wing(String wingId, MutableShipStatsAPI carrierStats) {
        VanillaCombatData.WingRow row = data.wing(wingId);
        String hullId = row == null ? null : data.variantHull(row.variantId());
        VanillaCombatData.HullRow hull = hullId == null ? null : data.hull(hullId);
        if (hull == null) {
            return null;
        }
        MutableShipStatsAPI stats = TestStats.unrecorded();
        stats.getFluxCapacity().setBaseValue(hull.maxFlux());
        stats.getFluxDissipation().setBaseValue(hull.dissipation());
        stats.getMaxSpeed().setBaseValue(hull.maxSpeed());
        stats.getMaxArmorDamageReduction().setBaseValue(PaperRules.MAX_ARMOUR_DAMAGE_REDUCTION);
        stats.getMinArmorFraction().setBaseValue(PaperRules.MIN_ARMOUR_FRACTION);
        stats.getWeaponRangeMultPastThreshold().setBaseValue(1f);
        for (MutableStat damageTo : List.of(stats.getDamageToFighters(), stats.getDamageToMissiles(), stats.getDamageToFrigates(),
                stats.getDamageToDestroyers(), stats.getDamageToCruisers(), stats.getDamageToCapital())) {
            damageTo.setBaseValue(1f);
        }
        List<String> weaponIds = new ArrayList<>(data.variantWeapons(row.variantId()).values());
        hull.builtInWeapons().forEach((slotId, weaponId) -> {
            if (!data.variantWeapons(row.variantId()).containsKey(slotId)) {
                weaponIds.add(weaponId);
            }
        });
        PaperShip fighter = ship(wingId, hull, stats, weaponIds, List.of(), AfterCreation.NONE);
        return new PaperWing(wingId, row.fighters(), row.refitSeconds() * value(carrierStats.getFighterRefitTimeMult()),
                carrierStats.getFighterWingRange().computeEffective(row.range()), fighter);
    }

    private PaperWeapon weapon(VanillaCombatData.WeaponRow row, MutableShipStatsAPI stats, AfterCreation afterCreation) {
        PaperWeaponType type = switch (row.weaponType()) {
            case "MISSILE" -> PaperWeaponType.MISSILE;
            case "ENERGY" -> PaperWeaponType.ENERGY;
            default -> PaperWeaponType.BALLISTIC;
        };
        float damageMult = damageMult(stats, type, row.beam());
        StatBonus fluxBonus = fluxBonus(stats, type);
        float beamFluxMult = row.beam() ? value(stats.getBeamWeaponFluxCostMult()) : 1f;
        PaperWeapon.Firing firing;
        if (row.beam() && row.burstSize() <= 0f) {
            firing = new PaperWeapon.Beam(row.damagePerSecond() * damageMult, fluxCost(fluxBonus, row.energyPerSecond()) * beamFluxMult);
        } else if (row.beam()) {
            firing = new PaperWeapon.BurstBeam(row.damagePerSecond() * damageMult, row.chargeUp(), row.burstSize(), row.chargeDown(), row.burstDelay(),
                    row.fullChargeOnly(), fluxCost(fluxBonus, row.energyPerSecond()) * (row.chargeUp() + row.burstSize()) * beamFluxMult);
        } else {
            int burstSize = Math.max(1, Math.round(row.burstSize()));
            float fluxPerBurst = fluxCost(fluxBonus, row.chargeUp() * row.energyPerSecond())
                    + fluxCost(fluxBonus, row.energyPerShot()) * burstSize * row.barrels();
            firing = new PaperWeapon.Projectile(row.damagePerShot() * damageMult, row.barrels(), burstSize, row.chargeUp(), row.burstDelay(),
                    row.chargeDown(), fluxPerBurst);
        }
        PaperAim specAim = aim(row.hints());
        PaperAim aim = afterCreation.smallWeaponsPointDefense() && becomesPointDefense(row) && !specAim.pointDefense() ? PaperAim.POINT_DEFENSE : specAim;
        PaperWeapon.Ammo ammo = PaperWeapon.Ammo.UNLIMITED;
        if (row.ammo() > 0) {
            StatBonus ammoBonus = ammoBonus(stats, type);
            int maxAmmo = (int) (row.ammo() * ammoBonus.getBonusMult()) + Math.round(ammoBonus.getFlatBonus());
            ammo = new PaperWeapon.Ammo(maxAmmo, row.ammoPerSecond() * value(ammoRegen(stats, type)), row.reloadSize());
        }
        PaperWeapon.Missile missile = row.missile() ? new PaperWeapon.Missile(stats.getMissileHealthBonus().computeEffective(row.projectileHitpoints()),
                stats.getMissileMaxSpeedBonus().computeEffective(row.projectileSpeed()), row.flightSeconds(), row.submunitions()) : null;
        return new PaperWeapon(row.id(), type, damageType(row.damageType()), aim, firing, range(row, type, specAim, stats, afterCreation), ammo,
                value(rofMult(stats, type)), missile, critical(stats, type, row.beam()), row.hints().contains("FIRE_WHEN_INEFFICIENT"));
    }

    private static boolean becomesPointDefense(VanillaCombatData.WeaponRow row) {
        return "SMALL".equals(row.size()) && !"MISSILE".equals(row.weaponType()) && !row.hints().contains("STRIKE");
    }

    private static float fluxCost(StatBonus fluxBonus, float baseCost) {
        return baseCost <= 0f ? 0f : Math.max(0f, fluxBonus.computeEffective(baseCost));
    }

    private static float baseRangeFlat(VanillaCombatData.WeaponRow row, AfterCreation afterCreation) {
        float flat = 0f;
        if (afterCreation.beamsScattered() && row.beam() && row.range() >= SCATTER_RANGE_THRESHOLD) {
            flat -= (row.range() - SCATTER_RANGE_THRESHOLD) * (1f - SCATTER_RANGE_MULT);
        }
        if (!row.beam() && ("ENERGY".equals(row.weaponType()) || "HYBRID".equals(row.weaponType()))) {
            flat += afterCreation.energyBoltRange();
        }
        return flat + rangefinderBonus(row, afterCreation.rangefinder());
    }

    private static float rangefinderBonus(VanillaCombatData.WeaponRow row, Rangefinder rangefinder) {
        boolean ballisticMount = "BALLISTIC".equals(row.mountType()) || "HYBRID".equals(row.mountType());
        if (rangefinder == Rangefinder.NONE || !ballisticMount || row.hints().contains("PD")) {
            return 0f;
        }
        float bonus = switch (row.size()) {
            case "SMALL" -> rangefinder.smallBonus();
            case "MEDIUM" -> rangefinder.mediumBonus();
            default -> 0f;
        };
        if ("HYBRID".equals(row.mountType())) {
            bonus = Math.max(bonus * RANGEFINDER_HYBRID_MULT, RANGEFINDER_HYBRID_MIN_BONUS);
        }
        if (bonus == 0f) {
            return 0f;
        }
        return Math.max(0f, Math.min(bonus, rangefinder.maxRange() - row.range()));
    }

    private static float damageMult(MutableShipStatsAPI stats, PaperWeaponType type, boolean beam) {
        List<MutableStat> damageStats = new ArrayList<>();
        damageStats.add(switch (type) {
            case BALLISTIC -> stats.getBallisticWeaponDamageMult();
            case ENERGY -> stats.getEnergyWeaponDamageMult();
            case MISSILE -> stats.getMissileWeaponDamageMult();
        });
        if (beam) {
            damageStats.add(stats.getBeamWeaponDamageMult());
        }
        float percent = 0f;
        float flat = 0f;
        float mult = 1f;
        for (MutableStat damageStat : damageStats) {
            percent += damageStat.getPercentMod();
            flat += damageStat.getFlatMod();
            mult *= damageStat.getMult();
        }
        return Math.max(0f, 1f + percent / PERCENT + flat) * mult;
    }

    private static float range(VanillaCombatData.WeaponRow row, PaperWeaponType type, PaperAim aim, MutableShipStatsAPI stats,
                               AfterCreation afterCreation) {
        if (row.tags().contains(FIXED_RANGE_TAG)) {
            return row.range();
        }
        List<StatBonus> rangeBonuses = new ArrayList<>();
        rangeBonuses.add(switch (type) {
            case BALLISTIC -> stats.getBallisticWeaponRangeBonus();
            case ENERGY -> stats.getEnergyWeaponRangeBonus();
            case MISSILE -> stats.getMissileWeaponRangeBonus();
        });
        if (row.beam()) {
            rangeBonuses.add(stats.getBeamWeaponRangeBonus());
        }
        if (aim.pointDefense()) {
            rangeBonuses.add(row.beam() ? stats.getBeamPDWeaponRangeBonus() : stats.getNonBeamPDWeaponRangeBonus());
        }
        float percent = 0f;
        float flat = 0f;
        float mult = 1f;
        for (StatBonus rangeBonus : rangeBonuses) {
            percent += rangeBonus.getPercentMod();
            flat += rangeBonus.getFlatBonus();
            mult *= rangeBonus.getMult();
        }
        float range = ((row.range() + baseRangeFlat(row, afterCreation)) * (1f + percent / PERCENT) + flat) * mult;
        if (type == PaperWeaponType.MISSILE) {
            return range;
        }
        float threshold = value(stats.getWeaponRangeThreshold());
        if (threshold > 0f && range > threshold) {
            range = threshold + (range - threshold) * value(stats.getWeaponRangeMultPastThreshold());
        }
        return range;
    }

    private static PaperAim aim(Set<String> hints) {
        if (hints.contains("PD_ONLY")) {
            return hints.contains("ANTI_FTR") ? PaperAim.POINT_DEFENSE_ANTI_FIGHTER : PaperAim.POINT_DEFENSE_ONLY;
        }
        if (hints.contains("PD") && !hints.contains("PD_ALSO") && !hints.contains("STRIKE")) {
            return PaperAim.POINT_DEFENSE;
        }
        return hints.contains("ANTI_FTR") ? PaperAim.FIGHTERS_FIRST : PaperAim.SHIPS;
    }

    private static PaperWeapon.Critical critical(MutableShipStatsAPI stats, PaperWeaponType type, boolean beam) {
        WeaponAPI weapon = mock(WeaponAPI.class, withSettings().stubOnly());
        when(weapon.getType()).thenReturn(WeaponType.valueOf(type.name()));
        when(weapon.isBeam()).thenReturn(beam);
        float chance = CriticalHits.chancePercent(stats, weapon, null) / PERCENT;
        if (chance <= 0f) {
            return PaperWeapon.Critical.NONE;
        }
        return new PaperWeapon.Critical(chance, CriticalHits.damageBonusPercent(stats, weapon) / PERCENT);
    }

    private static PaperDamageType damageType(String damageType) {
        return switch (damageType) {
            case "KINETIC" -> PaperDamageType.KINETIC;
            case "HIGH_EXPLOSIVE" -> PaperDamageType.HIGH_EXPLOSIVE;
            case "FRAGMENTATION" -> PaperDamageType.FRAGMENTATION;
            case "ENERGY" -> PaperDamageType.ENERGY;
            default -> PaperDamageType.OTHER;
        };
    }

    private static StatBonus fluxBonus(MutableShipStatsAPI stats, PaperWeaponType type) {
        return switch (type) {
            case BALLISTIC -> stats.getBallisticWeaponFluxCostMod();
            case ENERGY -> stats.getEnergyWeaponFluxCostMod();
            case MISSILE -> stats.getMissileWeaponFluxCostMod();
        };
    }

    private static StatBonus ammoBonus(MutableShipStatsAPI stats, PaperWeaponType type) {
        return switch (type) {
            case BALLISTIC -> stats.getBallisticAmmoBonus();
            case ENERGY -> stats.getEnergyAmmoBonus();
            case MISSILE -> stats.getMissileAmmoBonus();
        };
    }

    private static MutableStat ammoRegen(MutableShipStatsAPI stats, PaperWeaponType type) {
        return switch (type) {
            case BALLISTIC -> stats.getBallisticAmmoRegenMult();
            case ENERGY -> stats.getEnergyAmmoRegenMult();
            case MISSILE -> stats.getMissileAmmoRegenMult();
        };
    }

    private static MutableStat rofMult(MutableShipStatsAPI stats, PaperWeaponType type) {
        return switch (type) {
            case BALLISTIC -> stats.getBallisticRoFMult();
            case ENERGY -> stats.getEnergyRoFMult();
            case MISSILE -> stats.getMissileRoFMult();
        };
    }

    private static PaperBonus bonus(StatBonus statBonus) {
        return new PaperBonus(statBonus.getPercentMod(), statBonus.getFlatBonus(), statBonus.getMult());
    }

    private static float value(MutableStat stat) {
        return stat.getModifiedValue();
    }
}
