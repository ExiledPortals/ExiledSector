package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.i18n.I18n;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.unlocked.LineArgs;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.onhit.ConcussionShells;
import exiledsector.skills.skilleffect.onhit.DisintegrationListener;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.skills.skilleffect.onhit.ShotRateChance;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;

import java.util.List;
import java.util.function.BiConsumer;

import static exiledsector.items.unlocked.LineArgs.COUNTED;
import static exiledsector.items.unlocked.LineArgs.args;
import static exiledsector.items.unlocked.LineArgs.seconds;

public enum UnlockedWeaponModifier implements WeaponSpecEffect {

    UNLOCKED_WEAPON_DAMAGE_PERCENT(UnlockedWeaponCombatLine.damage(UnlockedWeaponDamageListener.DAMAGE_KEY)),
    UNLOCKED_WEAPON_RANGE_PERCENT(UnlockedWeaponCombatLine.rangePercent()),
    UNLOCKED_WEAPON_RANGE_FLAT(spec((edit, value) -> edit.setRange(edit.spec().getMaxRange() + value))),
    UNLOCKED_WEAPON_SHIELD_DAMAGE_PERCENT(UnlockedWeaponCombatLine.damage(UnlockedWeaponDamageListener.SHIELD_KEY)),
    UNLOCKED_WEAPON_ARMOR_DAMAGE_PERCENT(UnlockedWeaponCombatLine.damage(UnlockedWeaponDamageListener.ARMOR_KEY)),
    UNLOCKED_WEAPON_HULL_DAMAGE_PERCENT(UnlockedWeaponCombatLine.damage(UnlockedWeaponDamageListener.HULL_KEY)),
    UNLOCKED_WEAPON_RATE_OF_FIRE_PERCENT(spec(WeaponSpecEdit::raiseRateOfFire)),
    UNLOCKED_WEAPON_RECOIL_MULT(spec(WeaponSpecEdit::cutRecoil)),
    UNLOCKED_WEAPON_DAMAGE_TO_ENERGY_CONVERSION_PERCENT(DamageType.ENERGY),
    UNLOCKED_WEAPON_DAMAGE_TO_FRAGMENTATION_CONVERSION_PERCENT(DamageType.FRAGMENTATION),
    UNLOCKED_WEAPON_DAMAGE_TO_HIGH_EXPLOSIVE_CONVERSION_PERCENT(DamageType.HIGH_EXPLOSIVE),
    UNLOCKED_WEAPON_DAMAGE_TO_KINETIC_CONVERSION_PERCENT(DamageType.KINETIC),
    UNLOCKED_WEAPON_DAMAGE_TO_EMP_CONVERSION_PERCENT(UnlockedWeaponCombatLine.hitMix(UnlockedWeaponHitMixListener.EMP_CONVERSION_KEY)),
    UNLOCKED_WEAPON_MISSILE_AND_FIGHTER_DAMAGE_PERCENT(UnlockedWeaponCombatLine.damage(UnlockedWeaponDamageListener.MISSILE_AND_FIGHTER_KEY)),
    UNLOCKED_WEAPON_MISSILE_HITPOINTS_PERCENT(spec(WeaponSpecEdit::raiseMissileHitpoints)),
    UNLOCKED_WEAPON_BEAM_HARD_FLUX_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.BEAM_WEAPON_HARD_FLUX_PERCENT)),
    UNLOCKED_WEAPON_EVERY_FOURTH_HIT_DAMAGE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.EVERY_FOURTH_HIT_DAMAGE_PERCENT)),
    UNLOCKED_WEAPON_FLUX_LEVEL_DAMAGE_PERCENT(UnlockedWeaponCombatLine.damage(UnlockedWeaponDamageListener.FLUX_LEVEL_KEY)),
    UNLOCKED_WEAPON_SPEED_DAMAGE_PERCENT(UnlockedWeaponCombatLine.damage(UnlockedWeaponDamageListener.SPEED_KEY)),
    UNLOCKED_WEAPON_EARLY_BATTLE_DAMAGE_PERCENT(UnlockedWeaponCombatLine.damage(UnlockedWeaponDamageListener.EARLY_BATTLE_KEY),
            seconds(UnlockedWeaponDamageListener.EARLY_BATTLE_SECONDS)),
    UNLOCKED_WEAPON_FLUX_COST_MULT(spec((edit, value) -> edit.scaleFluxCost(WeaponSpecEdit.lowered(1f, value)))),
    UNLOCKED_WEAPON_ORDNANCE_POINT_COST_FLAT(spec(WeaponSpecEdit::lowerOrdnancePointCost)),
    UNLOCKED_WEAPON_HELIX_BEAM(spec((edit, value) -> edit.scaleDamage(WeaponSpecEdit.lowered(1f, value))), UnlockedWeaponCombatLine.helix()),
    UNLOCKED_WEAPON_SPLIT_TARGETS_FLAT(spec((edit, value) -> edit.makeBeamInstant()),
            UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.BEAM_WEAPON_SPLIT_TARGETS_FLAT), COUNTED),
    UNLOCKED_WEAPON_SHIELD_REFRACTION_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.NON_BEAM_ENERGY_WEAPON_REFRACTION_CHANCE_PERCENT),
            args(line -> line.arg("falloff", OnHitSkillEffect.REFRACTION_FALLOFF_PERCENT))),
    UNLOCKED_WEAPON_PHASE_EXIT_DAMAGE_PERCENT(UnlockedWeaponCombatLine.damage(UnlockedWeaponDamageListener.PHASE_EXIT_KEY),
            seconds(UnlockedWeaponDamageListener.PHASE_EXIT_TAPER_SECONDS)),
    UNLOCKED_WEAPON_PIERCE_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.BALLISTIC_WEAPON_PIERCE_CHANCE_PERCENT)),
    UNLOCKED_WEAPON_DISABLE_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.LARGE_BALLISTIC_HIT_DISABLE_CHANCE_PERCENT)) {
        @Override
        StyledText descriptionOn(float magnitude, WeaponSpecAPI weaponSpec, MutableShipStatsAPI shipStats) {
            float chancePercent = ConcussionShells.chancePercent(magnitude, weaponSpec.getDerivedStats(), shipStats);
            return Translation.msg(messageKey() + ON_WEAPON_SUFFIX).arg("value", Math.round(chancePercent)).styled();
        }
    },
    UNLOCKED_WEAPON_PROJECTILE_SPEED_PERCENT(spec(WeaponSpecEdit::raiseProjectileSpeed)),
    UNLOCKED_WEAPON_MISSILE_SPEED_PERCENT(spec(WeaponSpecEdit::raiseMissileSpeed)),
    UNLOCKED_WEAPON_ADDED_FRAGMENTATION_DAMAGE_PERCENT(UnlockedWeaponCombatLine.hitMix(UnlockedWeaponHitMixListener.addedKey(DamageType.FRAGMENTATION))),
    UNLOCKED_WEAPON_ADDED_ENERGY_DAMAGE_PERCENT(UnlockedWeaponCombatLine.hitMix(UnlockedWeaponHitMixListener.addedKey(DamageType.ENERGY))),
    UNLOCKED_WEAPON_ADDED_KINETIC_DAMAGE_PERCENT(UnlockedWeaponCombatLine.hitMix(UnlockedWeaponHitMixListener.addedKey(DamageType.KINETIC))),
    UNLOCKED_WEAPON_ADDED_HIGH_EXPLOSIVE_DAMAGE_PERCENT(UnlockedWeaponCombatLine.hitMix(UnlockedWeaponHitMixListener.addedKey(DamageType.HIGH_EXPLOSIVE))),
    UNLOCKED_WEAPON_ADDED_EMP_DAMAGE_PERCENT(UnlockedWeaponCombatLine.hitMix(UnlockedWeaponHitMixListener.ADDED_EMP_KEY)),
    UNLOCKED_WEAPON_AMMO_CAPACITY_PERCENT(UnlockedWeaponCombatLine.ammoCapacity()),
    UNLOCKED_WEAPON_AMMO_REGENERATION_PERCENT(UnlockedWeaponCombatLine.ammoRegeneration()),
    UNLOCKED_WEAPON_ALSO_TARGETS_MISSILES_AND_FIGHTERS(spec((edit, value) -> edit.addAiHint(AIHints.PD_ALSO))),
    UNLOCKED_WEAPON_CHARGE_UP_PERCENT(spec(WeaponSpecEdit::speedUpChargeUp)),
    UNLOCKED_WEAPON_MISSILE_MANEUVERABILITY_PERCENT(spec(WeaponSpecEdit::raiseMissileManeuverability)),
    UNLOCKED_WEAPON_MISSILE_TOP_SPEED_MULT(spec(WeaponSpecEdit::lowerMissileTopSpeed)),
    UNLOCKED_WEAPON_HOMING_MISSILES(spec((edit, value) -> edit.makeMissilesHome(
            I18n.forGameText(() -> Translation.msg("unlockedWeapon.tracking.homing").text())))),
    UNLOCKED_WEAPON_BEAM_RIFT_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.BEAM_RIFT_STRIKE_CHANCE_PERCENT)),
    UNLOCKED_WEAPON_PROJECTILE_ECHO_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.NON_MISSILE_PROJECTILE_ECHO_CHANCE_PERCENT)),
    UNLOCKED_WEAPON_ADAPTIVE_DAMAGE_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.ADAPTIVE_DAMAGE_TYPE_CHANCE_PERCENT)),
    UNLOCKED_WEAPON_HULL_REFRACTION_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.NON_BEAM_ENERGY_WEAPON_HULL_REFRACTION_CHANCE_PERCENT),
            args(line -> line.arg("falloff", OnHitSkillEffect.REFRACTION_FALLOFF_PERCENT))),
    UNLOCKED_WEAPON_ADDITIONAL_PIERCES_FLAT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.BALLISTIC_WEAPON_ADDITIONAL_PIERCES_FLAT), COUNTED),
    UNLOCKED_WEAPON_ION_ARC_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.ION_ARC_CHANCE_PERCENT),
            args(line -> line.arg("damage", OnHitSkillEffect.ION_ARC_DAMAGE_PERCENT))),
    UNLOCKED_WEAPON_HULL_HIT_ARC_CHANCE_PERCENT(spec((edit, value) -> edit.recolourProjectile(UnlockedWeaponArcListener.PROJECTILE_FRINGE,
            UnlockedWeaponArcListener.PROJECTILE_CORE)), UnlockedWeaponCombatLine.hullHitArc(), args(line -> line.arg("emp", UnlockedWeaponArcListener.ARC_EMP))),
    UNLOCKED_WEAPON_RIFT_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.RIFT_STRIKE_CHANCE_PERCENT)),
    UNLOCKED_WEAPON_SOLAR_EXPLOSIONS_FLAT(spec((edit, value) -> edit.recolourBeam(SolarLanceListener.BEAM_FRINGE, SolarLanceListener.BEAM_CORE,
            SolarLanceListener.BEAM_GLOW)), UnlockedWeaponCombatLine.solarExplosions(), COUNTED),
    UNLOCKED_WEAPON_ARMOR_BURN_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.ARMOR_BURN_DAMAGE_PERCENT),
            seconds(OnHitSkillEffect.ARMOR_BURN_SECONDS)),
    UNLOCKED_WEAPON_REPAIR_DISRUPTION_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.HULL_HIT_REPAIR_DISRUPTION_CHANCE_PERCENT),
            seconds(OnHitSkillEffect.REPAIR_DISRUPTION_SECONDS)),
    UNLOCKED_WEAPON_MISSILE_SNARE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.MISSILE_SNARE_TOP_SPEED_MULT),
            seconds(OnHitSkillEffect.MISSILE_SNARE_SECONDS)),
    UNLOCKED_WEAPON_MISSILE_ARC_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.MISSILE_HIT_FOCAL_BURST_SHARE_PERCENT),
            args(line -> line.arg("range", OnHitSkillEffect.MISSILE_ARC_RANGE))),
    UNLOCKED_WEAPON_MISSILE_RIFT_SERIES_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.MISSILE_HIT_RIFT_SERIES_CHANCE_PERCENT),
            args(line -> line.arg("count", OnHitSkillEffect.RIFTS_PER_SERIES))),
    UNLOCKED_WEAPON_RESERVE_RELOAD_PERCENT(UnlockedWeaponCombatLine.reusing(WeaponSkillEffect.MISSILE_RESERVE_RELOAD_PERCENT)),
    UNLOCKED_WEAPON_RELOAD_PERCENT_PER_MINUTE(UnlockedWeaponCombatLine.damage(UnlockedWeaponDamageListener.RELOAD_PER_MINUTE_KEY)),
    UNLOCKED_WEAPON_AMMO_SAVE_CHANCE_PERCENT(UnlockedWeaponCombatLine.reusing(WeaponSkillEffect.BALLISTIC_AND_ENERGY_WEAPON_AMMO_SAVE_CHANCE_PERCENT)),
    UNLOCKED_WEAPON_CRITICAL_STRIKE_CHANCE_FLAT(UnlockedWeaponCombatLine.critical(CriticalHits.Stat.CHANCE.weaponFlatKey())),
    UNLOCKED_WEAPON_CRITICAL_STRIKE_CHANCE_PERCENT(UnlockedWeaponCombatLine.critical(CriticalHits.Stat.CHANCE.weaponPercentKey())),
    UNLOCKED_WEAPON_CRITICAL_STRIKE_MULTIPLIER_FLAT(UnlockedWeaponCombatLine.critical(CriticalHits.Stat.DAMAGE_BONUS.weaponFlatKey())),
    UNLOCKED_WEAPON_SNARE_STACKS(UnlockedWeaponCombatLine.snareStacks(), snareArgs()),
    UNLOCKED_WEAPON_SYSTEM_COOLDOWN_CHANCE_PERCENT(UnlockedWeaponCombatLine.systemCooldown(), systemCooldownArgs()) {
        @Override
        StyledText descriptionOn(float magnitude, WeaponSpecAPI weaponSpec, MutableShipStatsAPI shipStats) {
            float chancePercent = ShotRateChance.percent(magnitude, weaponSpec.isBeam(), weaponSpec.getDerivedStats(), weaponSpec.getType(), shipStats);
            return lineArgs().addTo(Translation.msg(messageKey() + ON_WEAPON_SUFFIX).arg("value", Math.round(chancePercent))).styled();
        }
    },
    UNLOCKED_WEAPON_KILL_FIRE_RATE_MULT(UnlockedWeaponCombatLine.killFrenzy(KillFrenzyListener.FIRE_RATE_KEY), seconds(KillFrenzyListener.FRENZY_SECONDS)),
    UNLOCKED_WEAPON_KILL_FLUX_COST_MULT(UnlockedWeaponCombatLine.killFrenzy(KillFrenzyListener.FLUX_COST_KEY), seconds(KillFrenzyListener.FRENZY_SECONDS)),
    UNLOCKED_WEAPON_HIT_SHIELD_DAMAGE_TAKEN_MULT(UnlockedWeaponCombatLine.shieldDisruption(), seconds(TargetDebuffListener.DEBUFF_SECONDS)),
    UNLOCKED_WEAPON_HIT_DAMAGE_DEALT_MULT(UnlockedWeaponCombatLine.damageSuppression(), seconds(TargetDebuffListener.DEBUFF_SECONDS)),
    UNLOCKED_WEAPON_AURA_COUNT_DAMAGE_PERCENT(UnlockedWeaponCombatLine.auraCountDamage()),
    UNLOCKED_WEAPON_DISINTEGRATION_ARMOR_DAMAGE_PERCENT(UnlockedWeaponCombatLine.disintegration(), seconds(DisintegrationListener.STRIP_SECONDS)),
    UNLOCKED_WEAPON_HIGH_TECH_AFFINITY_FLAT(List.of(SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT)),
    UNLOCKED_WEAPON_LOW_TECH_AFFINITY_FLAT(List.of(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT)),
    UNLOCKED_WEAPON_MIDLINE_AFFINITY_FLAT(List.of(SpecialSkillEffect.MIDLINE_AFFINITY_FLAT)),
    UNLOCKED_WEAPON_EACH_AFFINITY_FLAT(List.of(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT, SpecialSkillEffect.MIDLINE_AFFINITY_FLAT,
            SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT));

    static final String KEY_PREFIX = "unlockedWeapon.effect.";
    static final float FULL_CONVERSION_PERCENT = 100f;
    static final String ON_WEAPON_SUFFIX = ".onWeapon";

    private final BiConsumer<WeaponSpecEdit, Float> specChange;
    private final UnlockedWeaponCombatLine combatLine;
    private final List<SkillEffect> shipEffects;
    private final LineArgs lineArgs;

    UnlockedWeaponModifier(BiConsumer<WeaponSpecEdit, Float> specChange) {
        this(specChange, null);
    }

    UnlockedWeaponModifier(UnlockedWeaponCombatLine combatLine) {
        this(null, combatLine);
    }

    UnlockedWeaponModifier(UnlockedWeaponCombatLine combatLine, LineArgs lineArgs) {
        this(null, combatLine, lineArgs);
    }

    UnlockedWeaponModifier(DamageType convertedTo) {
        this((edit, value) -> {
            if (value >= FULL_CONVERSION_PERCENT) {
                edit.convertDamageTo(convertedTo);
            }
        }, UnlockedWeaponCombatLine.partialConversion(convertedTo));
    }

    UnlockedWeaponModifier(List<SkillEffect> shipEffects) {
        this(null, null, shipEffects, LineArgs.NONE);
    }

    UnlockedWeaponModifier(BiConsumer<WeaponSpecEdit, Float> specChange, UnlockedWeaponCombatLine combatLine) {
        this(specChange, combatLine, LineArgs.NONE);
    }

    UnlockedWeaponModifier(BiConsumer<WeaponSpecEdit, Float> specChange, UnlockedWeaponCombatLine combatLine, LineArgs lineArgs) {
        this(specChange, combatLine, List.of(), lineArgs);
    }

    UnlockedWeaponModifier(BiConsumer<WeaponSpecEdit, Float> specChange, UnlockedWeaponCombatLine combatLine, List<SkillEffect> shipEffects,
            LineArgs lineArgs) {
        this.specChange = specChange;
        this.combatLine = combatLine;
        this.shipEffects = shipEffects;
        this.lineArgs = lineArgs;
    }

    private static BiConsumer<WeaponSpecEdit, Float> spec(BiConsumer<WeaponSpecEdit, Float> change) {
        return change;
    }

    @Override
    public void applyTo(WeaponSpecEdit edit, float magnitude) {
        if (specChange != null) {
            specChange.accept(edit, magnitude);
        }
    }

    public boolean changesSpec() {
        return specChange != null;
    }

    public UnlockedWeaponCombatLine combatLine() {
        return combatLine;
    }

    public List<SkillEffect> shipEffects() {
        return shipEffects;
    }

    String messageKey() {
        return KEY_PREFIX + name();
    }

    LineArgs lineArgs() {
        return lineArgs;
    }

    public static LineArgs snareArgs() {
        return args(line -> line.arg("percent", SnareStacks.STACK_PERCENT).arg("seconds", SnareStacks.STACK_SECONDS)
                .arg("max", SnareStacks.MAX_STACKS));
    }

    public static LineArgs systemCooldownArgs() {
        return seconds(SystemCooldownListener.COOLDOWN_CUT_SECONDS);
    }

    public static LineArgs targetDebuffArgs() {
        return seconds(TargetDebuffListener.DEBUFF_SECONDS);
    }

    @Override
    public StyledText description(float magnitude) {
        return lineArgs.describe(Translation.msg(messageKey()), magnitude).styled();
    }

    StyledText descriptionOn(float magnitude, WeaponSpecAPI weaponSpec, MutableShipStatsAPI shipStats) {
        return description(magnitude);
    }
}
