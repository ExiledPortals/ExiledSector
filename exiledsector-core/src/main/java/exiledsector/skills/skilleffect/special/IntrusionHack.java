package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI.ShipEngineAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.impl.combat.CRPluginImpl;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class IntrusionHack {

    static final float BASE_RANGE = 900f;
    static final float COOLDOWN_SECONDS = 35f;
    static final float ICE_BACKLASH_OVERLOAD_SECONDS = 1f;

    private static final int ICE_BACKLASH_BEAMS = 4;

    enum Kind {
        WEAPONS("combat.intrusion.weapons"),
        ENGINES("combat.intrusion.engines"),
        DEFENSE("combat.intrusion.shields"),
        SYSTEM(null);

        private final String nameKey;

        Kind(String nameKey) {
            this.nameKey = nameKey;
        }
    }

    record Outcome(Kind kind, boolean blockedByIce, int disabledParts) {
    }

    private IntrusionHack() {
    }

    static float range(ShipAPI attacker, float rangeIncreasedPercent) {
        return BASE_RANGE * (1f + rangeIncreasedPercent / 100f) * attacker.getMutableStats().getEnergyWeaponRangeBonus().getBonusMult();
    }

    static int weaponsToDisable(int hackableWeapons, float weaponShare, float effectiveness) {
        return Math.round(hackableWeapons * weaponShare * effectiveness) + 1;
    }

    static Outcome execute(ShipAPI attacker, ShipAPI target, IntrusionProfile profile, float strengthMult, float penetration) {
        Kind kind = pickKind(target);
        if (kind == null) {
            return null;
        }
        float effectiveness = IntrusionStrength.effectiveness(attacker, target, penetration) * strengthMult;
        Global.getSoundPlayer().playSound("system_recall_device", 1f, 1f, attacker.getLocation(), attacker.getVelocity());
        int beamCount = beamCount(target, effectiveness);
        if (IntrusionTargeting.hasExoticIce(target)) {
            bounceOffIce(attacker, target, beamCount, profile.remembersIce());
            return new Outcome(kind, true, 0);
        }
        int disabledParts = switch (kind) {
            case WEAPONS -> disableWeapons(attacker, target, profile.weaponShare(), effectiveness);
            case ENGINES -> disableEngines(attacker, target, profile.engineFlameoutShare(), effectiveness);
            case DEFENSE -> {
                overloadDefenses(attacker, target, profile.defenseOverloadSeconds() * effectiveness, beamCount);
                yield 0;
            }
            case SYSTEM -> {
                lockOutSystem(attacker, target, profile, effectiveness, beamCount);
                yield 0;
            }
        };
        announce(target, partName(kind, target), effectiveness);
        return new Outcome(kind, false, disabledParts);
    }

    private static String partName(Kind kind, ShipAPI target) {
        return switch (kind) {
            case WEAPONS, ENGINES -> gameText(kind.nameKey);
            case DEFENSE -> target.getPhaseCloak() != null ? target.getPhaseCloak().getDisplayName() : gameText(Kind.DEFENSE.nameKey);
            case SYSTEM -> target.getSystem().getDisplayName();
        };
    }

    private static Kind pickKind(ShipAPI target) {
        WeightedRandomPicker<Kind> picker = new WeightedRandomPicker<>();
        if (!target.getUsableWeapons().isEmpty()) {
            picker.add(Kind.WEAPONS, 1f);
        }
        ShipEngineControllerAPI engines = target.getEngineController();
        if (!engines.getShipEngines().isEmpty() && !engines.isFlamedOut()) {
            float weight = 0.8f;
            if (target.getShipAI() != null && target.getShipAI().getAIFlags().hasFlag(AIFlags.BACKING_OFF)) {
                weight *= 2.5f;
            }
            picker.add(Kind.ENGINES, target.isRetreating() ? 100f : weight);
        }
        if (target.getShield() != null || target.getPhaseCloak() != null) {
            float weight = 0.8f;
            if (target.getShipAI() != null && target.getShipAI().getAIFlags().hasFlag(AIFlags.HAS_INCOMING_DAMAGE)) {
                weight *= 2.5f;
            }
            picker.add(Kind.DEFENSE, weight);
        }
        ShipSystemAPI system = target.getSystem();
        if (system != null) {
            float weight = system.isOutOfAmmo() ? 0f : 1f;
            if (system.getId().contains("mine")) {
                weight += 2f;
            }
            picker.add(Kind.SYSTEM, weight);
        }
        return picker.isEmpty() ? null : picker.pick();
    }

    private static int beamCount(ShipAPI target, float effectiveness) {
        int beams = switch (target.getHullSize()) {
            case FIGHTER -> 2;
            case DESTROYER -> 4;
            case CRUISER -> 5;
            case CAPITAL_SHIP -> 7;
            default -> 3;
        };
        if (IntrusionStrength.isWeak(effectiveness)) {
            beams--;
        }
        if (IntrusionStrength.isStrong(effectiveness)) {
            beams++;
        }
        return beams;
    }

    private static void bounceOffIce(ShipAPI attacker, ShipAPI target, int beamCount, boolean remembersIce) {
        Global.getSoundPlayer().playSound("system_entropy_off", 1f, 1f, target.getLocation(), target.getVelocity());
        CyberwarfareBeams.floaty(target, gameText("combat.intrusion.iceFailed"), 4f);
        for (int beam = 0; beam < beamCount; beam++) {
            CyberwarfareBeams.link(attacker, target, 1f, 4f, CyberwarfareBeams.HACK_COLOR);
        }
        for (int beam = 0; beam < ICE_BACKLASH_BEAMS; beam++) {
            CyberwarfareBeams.link(target, attacker, 1f, 8f, Misc.getNegativeHighlightColor());
        }
        if (remembersIce) {
            IntrusionTargeting.rememberIce(attacker.getCaptain(), target);
        }
        attacker.getFluxTracker().beginOverloadWithTotalBaseDuration(ICE_BACKLASH_OVERLOAD_SECONDS);
        CyberwarfareBeams.floaty(attacker, gameText("combat.intrusion.iceBacklash"), 4f);
    }

    private static int disableWeapons(ShipAPI attacker, ShipAPI target, float weaponShare, float effectiveness) {
        WeightedRandomPicker<WeaponAPI> picker = new WeightedRandomPicker<>();
        int hackable = 0;
        for (WeaponAPI weapon : target.getUsableWeapons()) {
            if (CRPluginImpl.isOkToPermanentlyDisableStatic(target, weapon)) {
                picker.add(weapon, weapon.getSize().ordinal() + 1f);
                hackable++;
            }
        }
        int toDisable = weaponsToDisable(hackable, weaponShare, effectiveness);
        int disabled = 0;
        while (disabled < toDisable && !picker.isEmpty()) {
            WeaponAPI weapon = picker.pickAndRemove();
            CyberwarfareBeams.strike(attacker, weapon.getLocation(), 5f, Misc.getNegativeHighlightColor());
            weapon.disable(false);
            disabled++;
        }
        return disabled;
    }

    private static int disableEngines(ShipAPI attacker, ShipAPI target, float flameoutShare, float effectiveness) {
        ShipEngineControllerAPI controller = target.getEngineController();
        float limit = controller.getFlameoutFraction() * flameoutShare * effectiveness;
        List<ShipEngineAPI> engines = new ArrayList<>(controller.getShipEngines());
        Collections.shuffle(engines);
        float disabledContribution = 0f;
        int disabled = 0;
        for (ShipEngineAPI engine : engines) {
            if (!engine.isDisabled() && disabledContribution + engine.getContribution() <= limit) {
                disabledContribution += engine.getContribution();
                disableEngine(attacker, engine);
                disabled++;
            }
        }
        if (disabled == 0) {
            for (ShipEngineAPI engine : engines) {
                if (!engine.isDisabled()) {
                    engine.disable(false);
                    disabled++;
                    break;
                }
            }
        }
        controller.computeEffectiveStats(target == Global.getCombatEngine().getPlayerShip());
        return disabled;
    }

    private static void disableEngine(ShipAPI attacker, ShipEngineAPI engine) {
        CyberwarfareBeams.strike(attacker, engine.getLocation(), 5f, CyberwarfareBeams.HACK_COLOR);
        engine.disable(false);
    }

    private static void overloadDefenses(ShipAPI attacker, ShipAPI target, float overloadSeconds, int beamCount) {
        boolean shieldUp = target.getShield() != null && target.getShield().isOn();
        for (int beam = 0; beam < beamCount; beam++) {
            Vector2f to = shieldUp ? CyberwarfareBeams.shieldEdgePoint(target) : CyberwarfareBeams.spreadPoint(target);
            CyberwarfareBeams.strike(attacker, to, 5f, CyberwarfareBeams.HACK_COLOR);
        }
        target.getFluxTracker().beginOverloadWithTotalBaseDuration(overloadSeconds);
    }

    private static void lockOutSystem(ShipAPI attacker, ShipAPI target, IntrusionProfile profile, float effectiveness, int beamCount) {
        ShipSystemAPI system = target.getSystem();
        for (int beam = 0; beam < beamCount; beam++) {
            CyberwarfareBeams.link(attacker, target, 1f, 5f, CyberwarfareBeams.HACK_COLOR);
        }
        target.getFluxTracker().beginOverloadWithTotalBaseDuration(profile.systemOverloadSeconds());
        if (system.isActive()) {
            system.deactivate();
        }
        if (system.getAmmoPerSecond() > 0f) {
            system.setAmmo(0);
        }
        system.setCooldownRemaining(profile.systemLockoutSeconds() * effectiveness);
    }

    private static void announce(ShipAPI target, String partName, float effectiveness) {
        String key;
        if (IntrusionStrength.isWeak(effectiveness)) {
            key = "combat.intrusion.weak";
        } else if (IntrusionStrength.isStrong(effectiveness)) {
            key = "combat.intrusion.strong";
        } else {
            key = "combat.intrusion.normal";
        }
        Global.getSoundPlayer().playSound("disabled_large_crit", 1f, 2f, target.getLocation(), target.getVelocity());
        String text = I18n.forGameText(() -> Translation.msg(key).arg("part", partName).text());
        CyberwarfareBeams.floaty(target, text, Math.max(6f * effectiveness, 3f));
    }

    private static String gameText(String key) {
        return Translation.gameText(key);
    }
}
