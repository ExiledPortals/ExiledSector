package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.i18n.Message;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.weapon.UnlockedWeaponCombatLine;
import exiledsector.items.weapon.UnlockedWeaponModifier;
import exiledsector.modifiers.ModifierEffect;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.onhit.DisintegrationListener;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;

import java.util.function.BiConsumer;

public enum UnlockedLpcModifier implements ModifierEffect {

    UNLOCKED_LPC_WEAPON_DAMAGE_PERCENT(StrikecraftLine.launched(FighterSkillEffect.FIGHTER_WEAPON_DAMAGE_PERCENT)),
    UNLOCKED_LPC_SHIELD_DAMAGE_PERCENT(StrikecraftLine.stat(StatMode.PERCENT, StatTarget.stat(MutableShipStatsAPI::getDamageToTargetShieldsMult))),
    UNLOCKED_LPC_ARMOR_DAMAGE_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.armorDamage())),
    UNLOCKED_LPC_HULL_DAMAGE_PERCENT(StrikecraftLine.stat(StatMode.PERCENT, StatTarget.stat(MutableShipStatsAPI::getDamageToTargetHullMult))),
    UNLOCKED_LPC_MISSILE_AND_FIGHTER_DAMAGE_PERCENT(StrikecraftLine.stat(StatMode.PERCENT, StatTarget.all(
            StatTarget.stat(MutableShipStatsAPI::getDamageToMissiles), StatTarget.stat(MutableShipStatsAPI::getDamageToFighters)))),
    UNLOCKED_LPC_RATE_OF_FIRE_PERCENT(StrikecraftLine.launched(FighterSkillEffect.FIGHTER_RATE_OF_FIRE_PERCENT)),
    UNLOCKED_LPC_WEAPON_RANGE_PERCENT(StrikecraftLine.launched(FighterSkillEffect.FIGHTER_WEAPON_RANGE_PERCENT)),
    UNLOCKED_LPC_TOP_SPEED_PERCENT(StrikecraftLine.launched(FighterSkillEffect.FIGHTER_TOP_SPEED_PERCENT)),
    UNLOCKED_LPC_MANEUVERABILITY_PERCENT(StrikecraftLine.stat(StatMode.PERCENT, StatTarget.all(StatTarget.stat(MutableShipStatsAPI::getAcceleration),
            StatTarget.stat(MutableShipStatsAPI::getDeceleration), StatTarget.stat(MutableShipStatsAPI::getMaxTurnRate),
            StatTarget.stat(MutableShipStatsAPI::getTurnAcceleration)))),
    UNLOCKED_LPC_ARMOR_PERCENT(StrikecraftLine.armor(StatMode.PERCENT)),
    UNLOCKED_LPC_HULL_PERCENT(StrikecraftLine.hullPercent()),
    UNLOCKED_LPC_CRITICAL_STRIKE_CHANCE_FLAT(StrikecraftLine.launched(FighterSkillEffect.FIGHTER_CRITICAL_STRIKE_CHANCE_FLAT)),
    UNLOCKED_LPC_CRITICAL_STRIKE_CHANCE_PERCENT(StrikecraftLine.launched(FighterSkillEffect.FIGHTER_CRITICAL_STRIKE_CHANCE_PERCENT)),
    UNLOCKED_LPC_DAMAGE_PERCENT_PER_NEARBY_STRIKECRAFT(UnlockedLpcModifier::swarmLink) {
        @Override
        Message withArgs(Message line) {
            return line.arg("range", FighterSkillEffect.SWARM_LINK_RANGE).arg("max", SWARM_LINK_MAX_DAMAGE_PERCENT);
        }
    },
    UNLOCKED_LPC_MARKING_DAMAGE_PERCENT_PER_HIT(WingMarkListener.line()) {
        @Override
        Message withArgs(Message line) {
            return line.arg("max", WingMarkListener.MAX_DAMAGE_PERCENT);
        }
    },
    UNLOCKED_LPC_DAMAGE_PERCENT_PER_LOST_STRIKECRAFT(WingLossDamageListener.line()) {
        @Override
        Message withArgs(Message line) {
            return line.arg("seconds", WingLossDamageListener.LOSS_SECONDS).arg("max", WingLossDamageListener.MAX_DAMAGE_PERCENT);
        }
    },
    UNLOCKED_LPC_RIFT_STRIKE_CHANCE_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.RIFT_STRIKE_CHANCE_PERCENT))),
    UNLOCKED_LPC_EVERY_FOURTH_HIT_DAMAGE_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.EVERY_FOURTH_HIT_DAMAGE_PERCENT))),
    UNLOCKED_LPC_ENGAGEMENT_RANGE_FLAT(spec(WingSpecEdit::addRange)),
    UNLOCKED_LPC_ENGAGEMENT_RANGE_PERCENT(spec(WingSpecEdit::raiseRange)),
    UNLOCKED_LPC_REFIT_TIME_MULT(spec(WingSpecEdit::shortenRefitTime)),
    UNLOCKED_LPC_ORDNANCE_POINT_COST_FLAT(spec(WingSpecEdit::lowerOrdnancePointCost)),
    UNLOCKED_LPC_EXTRA_ORDNANCE_POINT_COST_FLAT(spec(WingSpecEdit::raiseOrdnancePointCost)),
    UNLOCKED_LPC_BURN_DRIVE(spec((edit, value) -> edit.giveShipSystem(UnlockedLpcModifier.BURN_DRIVE_SYSTEM_ID)), WingBurnDrive.line()),
    UNLOCKED_LPC_DAMAGE_TAKEN_MULT(StrikecraftLine.launchedReduction(FighterSkillEffect.FIGHTER_DAMAGE_TAKEN_MULT)),
    UNLOCKED_LPC_MISSILE_SPEED_PERCENT(StrikecraftLine.stat(StatMode.PERCENT, StatTarget.all(StatTarget.bonus(MutableShipStatsAPI::getMissileMaxSpeedBonus),
            StatTarget.bonus(MutableShipStatsAPI::getMissileAccelerationBonus)))),
    UNLOCKED_LPC_ADDED_EMP_DAMAGE_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.addedEmp())),
    UNLOCKED_LPC_ARMOR_BURN_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.ARMOR_BURN_DAMAGE_PERCENT))) {
        @Override
        Message withArgs(Message line) {
            return line.arg("seconds", OnHitSkillEffect.ARMOR_BURN_SECONDS);
        }
    },
    UNLOCKED_LPC_EXTRA_STRIKECRAFT_FLAT(spec(WingSpecEdit::addFighters)),
    UNLOCKED_LPC_ARMOR_FLAT(StrikecraftLine.armor(StatMode.FLAT)),
    UNLOCKED_LPC_SHIELD_DAMAGE_TAKEN_MULT(StrikecraftLine.reduction(StatTarget.stat(MutableShipStatsAPI::getShieldDamageTakenMult))),
    UNLOCKED_LPC_DAMAGE_TO_ENERGY_CONVERSION_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.hitConversion(DamageType.ENERGY))),
    UNLOCKED_LPC_DAMAGE_TO_FRAGMENTATION_CONVERSION_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.hitConversion(DamageType.FRAGMENTATION))),
    UNLOCKED_LPC_DAMAGE_TO_HIGH_EXPLOSIVE_CONVERSION_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.hitConversion(DamageType.HIGH_EXPLOSIVE))),
    UNLOCKED_LPC_DAMAGE_TO_KINETIC_CONVERSION_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.hitConversion(DamageType.KINETIC))),
    UNLOCKED_LPC_DAMAGE_TO_EMP_CONVERSION_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.empConversion())),
    UNLOCKED_LPC_CRITICAL_STRIKE_MULTIPLIER_FLAT(StrikecraftLine.launched(FighterSkillEffect.FIGHTER_CRITICAL_STRIKE_MULTIPLIER_FLAT)),
    UNLOCKED_LPC_DEATH_BURST_DAMAGE_FLAT(StrikecraftLine.local(FighterSkillEffect.STRIKECRAFT_DEATH_BURST_DAMAGE_FLAT)) {
        @Override
        Message withArgs(Message line) {
            return line.arg("range", FighterSkillEffect.DEATH_BURST_RADIUS);
        }
    },
    UNLOCKED_LPC_SHARED_DAMAGE_PERCENT(StrikecraftLine.local(FighterSkillEffect.FIGHTER_WING_SHARED_DAMAGE_PERCENT)),
    UNLOCKED_LPC_DAMAGE_TAKEN_MULT_PER_STRIKECRAFT(StrikecraftLine.local(FighterSkillEffect.FIGHTER_WING_DAMAGE_TAKEN_MULT_PER_FIGHTER)) {
        @Override
        Message withArgs(Message line) {
            return line.arg("max", FighterSkillEffect.WING_NUMBERS_MAX_REDUCTION_PERCENT);
        }
    },
    UNLOCKED_LPC_SHARE_OF_CARRIER_WEAPON_BONUSES_PERCENT(StrikecraftLine.launched(FighterSkillEffect.STRIKECRAFT_SHARE_OF_CARRIER_WEAPON_BONUSES_PERCENT)),
    UNLOCKED_LPC_CARRIER_AURAS_AT_ANY_DISTANCE(StrikecraftLine.carrierAurasAtAnyDistance()),
    UNLOCKED_LPC_CRITICAL_STRIKES_EQUAL_TO_CARRIER(StrikecraftLine.localFlag(FighterSkillEffect.STRIKECRAFT_CRITICAL_STRIKES_EQUAL_TO_CARRIER)),
    UNLOCKED_LPC_GAIN_AFFINITY_BONUSES(StrikecraftLine.carrierAffinity()),
    UNLOCKED_LPC_ENGAGEMENT_RANGE_FROM_WEAPON_RANGE_PERCENT(spec(WingSpecEdit::shareCarrierWeaponRange)),
    UNLOCKED_LPC_SNARE_TOP_SPEED_MULT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.reusing(OnHitSkillEffect.MISSILE_SNARE_TOP_SPEED_MULT))) {
        @Override
        Message withArgs(Message line) {
            return line.arg("seconds", OnHitSkillEffect.MISSILE_SNARE_SECONDS);
        }
    },
    UNLOCKED_LPC_ADDED_FRAGMENTATION_DAMAGE_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.addedDamage(DamageType.FRAGMENTATION))),
    UNLOCKED_LPC_SNARE_STACKS(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.snareStacks())) {
        @Override
        Message withArgs(Message line) {
            return UnlockedWeaponModifier.snareArgs(line);
        }
    },
    UNLOCKED_LPC_CARRIER_SYSTEM_COOLDOWN_CHANCE_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.carrierSystemCooldown())) {
        @Override
        Message withArgs(Message line) {
            return line.arg("seconds", UnlockedWeaponModifier.systemCooldownCutSeconds());
        }
    },
    UNLOCKED_LPC_HIT_SHIELD_DAMAGE_TAKEN_MULT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.shieldDisruption())) {
        @Override
        Message withArgs(Message line) {
            return line.arg("seconds", UnlockedWeaponModifier.targetDebuffSeconds());
        }
    },
    UNLOCKED_LPC_POINT_DEFENSE_DAMAGE_TAKEN_MULT(PointDefenseWard.line()),
    UNLOCKED_LPC_NEARBY_DEATH_DAMAGE_TAKEN_MULT(WingDeathWard.line()) {
        @Override
        Message withArgs(Message line) {
            return line.arg("range", WingDeathWard.WARD_RANGE).arg("seconds", WingDeathWard.WARD_SECONDS);
        }
    },
    UNLOCKED_LPC_CARRIER_AURA_COUNT_DAMAGE_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.auraCountDamage())),
    UNLOCKED_LPC_DISINTEGRATION_ARMOR_DAMAGE_PERCENT(StrikecraftLine.everyWeapon(UnlockedWeaponCombatLine.disintegration())) {
        @Override
        Message withArgs(Message line) {
            return line.arg("seconds", DisintegrationListener.STRIP_SECONDS);
        }
    };

    static final String KEY_PREFIX = "unlockedLpc.effect.";
    static final float SWARM_LINK_MAX_DAMAGE_PERCENT = 10f;
    static final String BURN_DRIVE_SYSTEM_ID = "burndrive";

    private final BiConsumer<WingSpecEdit, Float> specChange;
    private final StrikecraftLine strikecraftLine;

    UnlockedLpcModifier(BiConsumer<WingSpecEdit, Float> specChange) {
        this.specChange = specChange;
        this.strikecraftLine = null;
    }

    UnlockedLpcModifier(StrikecraftLine strikecraftLine) {
        this.specChange = null;
        this.strikecraftLine = strikecraftLine;
    }

    UnlockedLpcModifier(BiConsumer<WingSpecEdit, Float> specChange, StrikecraftLine strikecraftLine) {
        this.specChange = specChange;
        this.strikecraftLine = strikecraftLine;
    }

    private static BiConsumer<WingSpecEdit, Float> spec(BiConsumer<WingSpecEdit, Float> change) {
        return change;
    }

    private static void swarmLink(ShipAPI strikecraft, ShipAPI carrier, String modId, float value) {
        FighterSkillEffect.STRIKECRAFT_WEAPON_DAMAGE_PER_NEARBY_STRIKECRAFT_MAX_FLAT.apply(strikecraft.getMutableStats(), modId,
                SWARM_LINK_MAX_DAMAGE_PERCENT - FighterSkillEffect.SWARM_LINK_MAX_DAMAGE_PERCENT);
        StrikecraftLine.local(FighterSkillEffect.STRIKECRAFT_WEAPON_DAMAGE_PERCENT_PER_NEARBY_STRIKECRAFT).apply(strikecraft, carrier, modId, value);
    }

    void applyTo(WingSpecEdit edit, float magnitude) {
        if (specChange != null) {
            specChange.accept(edit, magnitude);
        }
    }

    boolean changesSpec() {
        return specChange != null;
    }

    StrikecraftLine strikecraftLine() {
        return strikecraftLine;
    }

    String messageKey() {
        return KEY_PREFIX + name();
    }

    Message withArgs(Message line) {
        return line;
    }

    @Override
    public StyledText description(float magnitude) {
        return withArgs(Translation.msg(messageKey()).arg("value", magnitude)).styled();
    }
}
