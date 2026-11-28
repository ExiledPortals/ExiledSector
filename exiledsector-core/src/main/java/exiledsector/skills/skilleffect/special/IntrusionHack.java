package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI.ShipEngineAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.combat.CRPluginImpl;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.CombatQueries;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.plugins.MagicFakeBeamPlugin;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

final class IntrusionHack {

    static final float BASE_RANGE = 900f;
    static final float COOLDOWN_SECONDS = 35f;
    static final float BASE_ECM_RATING = 10f;
    static final float MIN_EFFECTIVENESS = 0.35f;
    static final float MAX_EFFECTIVENESS = 2f;
    static final float ICE_BACKLASH_OVERLOAD_SECONDS = 1f;
    static final String TRIED_ON_OMEGA_FLAG = "$sotf_triedCyberOnOmega";
    static final String TRIED_ON_CONVICTION_FLAG = "$sotf_triedCyberOnALConviction";
    static final String CONVICTION_FIREWALL_SKILL = "AL_convictionfirewall";
    static final String OMEGA_HULL_STYLE = "OMEGA";
    static final Set<String> VULNERABLE_DMODS = Set.of("faulty_auto", HullMods.ILL_ADVISED, HullMods.GLITCHED_SENSORS,
            HullMods.FRAGILE_SUBSYSTEMS, HullMods.MALFUNCTIONING_COMMS);
    static final Color HACK_COLOR = new Color(85, 125, 255).brighter();

    private static final float SIZE_SCORE = 400f;
    private static final float ECM_SCORE = 50f;
    private static final float SHIP_TARGET_SCORE = 1000f;
    private static final float PLAYER_SHIP_TARGET_SCORE = 99999f;
    private static final float PLAYER_TARGET_SCORE_MULT = 1.5f;
    private static final float CIVILIAN_ECM_PENALTY = 3f;
    private static final float WEAK_EFFECTIVENESS = 0.65f;
    private static final float STRONG_EFFECTIVENESS = 1.35f;
    private static final float BEAM_FULL_SECONDS = 0.25f;
    private static final float BEAM_FADE_SECONDS = 0.5f;
    private static final float BEAM_SPREAD_SHARE = 0.35f;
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

    static boolean isValidTarget(ShipAPI attacker, ShipAPI target, IntrusionProfile profile) {
        if (!target.isAlive() || target.getOwner() == attacker.getOwner() || target.isFighter() || target.isPhased()
                || target.getCollisionClass() == CollisionClass.NONE || target.getVariant().hasHullMod(HullMods.VASTBULK)) {
            return false;
        }
        if (target.isStationModule()) {
            ShipAPI station = target.getParentStation();
            if (station == null || !station.getVariant().hasHullMod(HullMods.VASTBULK)) {
                return false;
            }
        }
        if (attacker.getHullSpec().hasTag(Tags.MONSTER) || profile.remembersIce() && alreadyBouncedOffIce(attacker.getCaptain(), target)) {
            return false;
        }
        return !target.getUsableWeapons().isEmpty() || !target.getEngineController().getShipEngines().isEmpty()
                || target.getShield() != null || target.getPhaseCloak() != null || target.getSystem() != null;
    }

    private static boolean alreadyBouncedOffIce(PersonAPI attackerCaptain, ShipAPI target) {
        if (attackerCaptain == null) {
            return false;
        }
        if (isOmega(target) && attackerCaptain.getMemoryWithoutUpdate().contains(TRIED_ON_OMEGA_FLAG)) {
            return true;
        }
        return hasConvictionFirewall(target) && attackerCaptain.getMemoryWithoutUpdate().contains(TRIED_ON_CONVICTION_FLAG);
    }

    private static boolean isOmega(ShipAPI target) {
        String hullStyle = target.getHullStyleId();
        return hullStyle != null && hullStyle.contains(OMEGA_HULL_STYLE);
    }

    private static boolean hasConvictionFirewall(ShipAPI target) {
        PersonAPI captain = target.getCaptain();
        return captain != null && captain.getStats().hasSkill(CONVICTION_FIREWALL_SKILL);
    }

    static ShipAPI findTarget(ShipAPI attacker, float range, IntrusionProfile profile) {
        ShipAPI playerShip = Global.getCombatEngine().getPlayerShip();
        ShipAPI best = null;
        float bestScore = -9999f;
        for (ShipAPI candidate : CombatQueries.shipsNear(attacker.getLocation(), range, other -> other.getOwner() != attacker.getOwner())) {
            if (Misc.getDistance(attacker.getLocation(), candidate.getLocation()) > range || !isValidTarget(attacker, candidate, profile)) {
                continue;
            }
            float score = targetScore(attacker, candidate, range, playerShip);
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    private static float targetScore(ShipAPI attacker, ShipAPI candidate, float range, ShipAPI playerShip) {
        float distance = Misc.getDistance(attacker.getLocation(), candidate.getLocation());
        float score = range - (distance - Misc.getTargetingRadius(attacker.getLocation(), candidate, false));
        score += SIZE_SCORE * candidate.getHullSize().ordinal() - 2f;
        score += (ecmRating(attacker) - ecmRating(candidate)) * ECM_SCORE;
        ShipAPI attackerTarget = attacker.getShipTarget();
        if (attackerTarget == candidate || candidate.getChildModulesCopy().contains(attackerTarget)) {
            score += attacker == playerShip ? PLAYER_SHIP_TARGET_SCORE : SHIP_TARGET_SCORE;
        }
        if (attacker.getOwner() == 0 && playerShip != null && playerShip.getShipTarget() != null) {
            if (playerShip.getShipTarget() == candidate || candidate.getChildModulesCopy().contains(attackerTarget)) {
                score *= PLAYER_TARGET_SCORE_MULT;
            }
        } else if (attacker.getOwner() == 0 && candidate.isRecentlyShotByPlayer()) {
            score *= PLAYER_TARGET_SCORE_MULT;
        }
        return score;
    }

    private static float ecmRating(ShipAPI ship) {
        return ship.getMutableStats().getDynamic().getValue(Stats.ELECTRONIC_WARFARE_FLAT);
    }

    static float effectiveness(ShipAPI attacker, ShipAPI target, float penetration) {
        float attackerRating = ecmRating(attacker) + BASE_ECM_RATING - subsystemPenalty(attacker.getVariant());
        float defenderRating = ecmRating(target) / penetration + BASE_ECM_RATING - subsystemPenalty(target.getVariant());
        float eccmFactor = eccmFactor(target.getMutableStats().getDynamic().getValue(Stats.ELECTRONIC_WARFARE_PENALTY_MULT), penetration);
        return effectiveness(attackerRating, defenderRating, eccmFactor);
    }

    static float effectiveness(float attackerRating, float defenderRating, float eccmFactor) {
        float effectiveness = Math.max(1f, attackerRating) / Math.max(1f, defenderRating) * eccmFactor;
        return Math.max(MIN_EFFECTIVENESS, Math.min(MAX_EFFECTIVENESS, effectiveness));
    }

    static float eccmFactor(float defenderPenaltyMult, float penetration) {
        float factor = defenderPenaltyMult < 1f ? 1f - defenderPenaltyMult / penetration : defenderPenaltyMult;
        return Math.min(1f, factor);
    }

    static float subsystemPenalty(ShipVariantAPI variant) {
        float penalty = 0f;
        if (variant.hasHullMod(HullMods.CIVGRADE) && !variant.hasHullMod(HullMods.MILITARIZED_SUBSYSTEMS)) {
            penalty += CIVILIAN_ECM_PENALTY;
        }
        for (String hullMod : variant.getHullMods()) {
            if (VULNERABLE_DMODS.contains(hullMod)) {
                penalty++;
            }
        }
        return penalty;
    }

    static int weaponsToDisable(int hackableWeapons, float weaponShare, float effectiveness) {
        return Math.round(hackableWeapons * weaponShare * effectiveness) + 1;
    }

    static Outcome execute(ShipAPI attacker, ShipAPI target, IntrusionProfile profile, float strengthMult, float penetration) {
        Kind kind = pickKind(target);
        if (kind == null) {
            return null;
        }
        float effectiveness = effectiveness(attacker, target, penetration) * strengthMult;
        Global.getSoundPlayer().playSound("system_recall_device", 1f, 1f, attacker.getLocation(), attacker.getVelocity());
        int beamCount = beamCount(target, effectiveness);
        if (isOmega(target) || hasConvictionFirewall(target)) {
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
        if (effectiveness <= WEAK_EFFECTIVENESS) {
            beams--;
        }
        if (effectiveness >= STRONG_EFFECTIVENESS) {
            beams++;
        }
        return beams;
    }

    private static void bounceOffIce(ShipAPI attacker, ShipAPI target, int beamCount, boolean remembersIce) {
        Global.getSoundPlayer().playSound("system_entropy_off", 1f, 1f, target.getLocation(), target.getVelocity());
        target.getFluxTracker().showOverloadFloatyIfNeeded(gameText("combat.intrusion.iceFailed"), HACK_COLOR, 4f, true);
        for (int beam = 0; beam < beamCount; beam++) {
            drawBeam(spreadPoint(attacker), spreadPoint(target), 1f, 4f, HACK_COLOR);
        }
        for (int beam = 0; beam < ICE_BACKLASH_BEAMS; beam++) {
            drawBeam(spreadPoint(target), spreadPoint(attacker), 1f, 8f, Misc.getNegativeHighlightColor());
        }
        PersonAPI captain = attacker.getCaptain();
        if (remembersIce && captain != null) {
            captain.getMemoryWithoutUpdate().set(isOmega(target) ? TRIED_ON_OMEGA_FLAG : TRIED_ON_CONVICTION_FLAG, true);
        }
        attacker.getFluxTracker().beginOverloadWithTotalBaseDuration(ICE_BACKLASH_OVERLOAD_SECONDS);
        attacker.getFluxTracker().showOverloadFloatyIfNeeded(gameText("combat.intrusion.iceBacklash"), HACK_COLOR, 4f, true);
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
            drawBeam(spreadPoint(attacker), weapon.getLocation(), BEAM_FULL_SECONDS, 5f, Misc.getNegativeHighlightColor());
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
        drawBeam(spreadPoint(attacker), engine.getLocation(), BEAM_FULL_SECONDS, 5f, HACK_COLOR);
        engine.disable(false);
    }

    private static void overloadDefenses(ShipAPI attacker, ShipAPI target, float overloadSeconds, int beamCount) {
        boolean shieldUp = target.getShield() != null && target.getShield().isOn();
        for (int beam = 0; beam < beamCount; beam++) {
            Vector2f to = shieldUp ? shieldEdgePoint(target) : spreadPoint(target);
            drawBeam(spreadPoint(attacker), to, BEAM_FULL_SECONDS, 5f, HACK_COLOR);
        }
        target.getFluxTracker().beginOverloadWithTotalBaseDuration(overloadSeconds);
    }

    private static Vector2f shieldEdgePoint(ShipAPI target) {
        float halfArc = target.getShield().getActiveArc() * 0.5f;
        float angle = target.getShield().getFacing() + (Math.random() > 0.5 ? -halfArc : halfArc);
        Vector2f offset = Misc.getUnitVectorAtDegreeAngle(angle);
        offset.scale(target.getShieldRadiusEvenIfNoShield() - 5f);
        return Vector2f.add(target.getShieldCenterEvenIfNoShield(), offset, null);
    }

    private static void lockOutSystem(ShipAPI attacker, ShipAPI target, IntrusionProfile profile, float effectiveness, int beamCount) {
        ShipSystemAPI system = target.getSystem();
        for (int beam = 0; beam < beamCount; beam++) {
            drawBeam(spreadPoint(attacker), spreadPoint(target), 1f, 5f, HACK_COLOR);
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
        if (effectiveness <= WEAK_EFFECTIVENESS) {
            key = "combat.intrusion.weak";
        } else if (effectiveness >= STRONG_EFFECTIVENESS) {
            key = "combat.intrusion.strong";
        } else {
            key = "combat.intrusion.normal";
        }
        Global.getSoundPlayer().playSound("disabled_large_crit", 1f, 2f, target.getLocation(), target.getVelocity());
        String text = I18n.forGameText(() -> Translation.msg(key).arg("part", partName).text());
        target.getFluxTracker().showOverloadFloatyIfNeeded(text, HACK_COLOR, Math.max(6f * effectiveness, 3f), true);
    }

    private static Vector2f spreadPoint(ShipAPI ship) {
        return Misc.getPointWithinRadius(ship.getShieldCenterEvenIfNoShield(), ship.getCollisionRadius() * BEAM_SPREAD_SHARE);
    }

    private static void drawBeam(Vector2f from, Vector2f to, float fullSeconds, float width, Color fringe) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || from == null || to == null) {
            return;
        }
        MagicFakeBeamPlugin.addBeam(fullSeconds, BEAM_FADE_SECONDS, width, from, Misc.getAngleInDegrees(from, to), Misc.getDistance(from, to),
                Color.WHITE, fringe);
    }

    private static String gameText(String key) {
        return Translation.gameText(key);
    }
}
