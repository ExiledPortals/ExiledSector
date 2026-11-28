package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.util.Misc;
import exiledsector.skills.skilleffect.CombatQueries;

import java.util.function.Predicate;

final class IntrusionTargeting {

    static final String TRIED_ON_OMEGA_FLAG = "$sotf_triedCyberOnOmega";
    static final String TRIED_ON_CONVICTION_FLAG = "$sotf_triedCyberOnALConviction";
    static final String CONVICTION_FIREWALL_SKILL = "AL_convictionfirewall";
    static final String OMEGA_HULL_STYLE = "OMEGA";
    static final float SIZE_SCORE = 400f;
    static final float SHIP_TARGET_SCORE = 1000f;
    static final float PLAYER_SHIP_TARGET_SCORE = 99999f;
    static final float PLAYER_TARGET_SCORE_MULT = 1.5f;
    private static final float ECM_SCORE = 50f;
    private static final float NO_SCORE = -9999f;

    private IntrusionTargeting() {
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
        if (attacker.getHullSpec().hasTag(Tags.MONSTER) || profile.remembersIce() && captainBouncedOffIce(attacker.getCaptain(), target)) {
            return false;
        }
        return !target.getUsableWeapons().isEmpty() || !target.getEngineController().getShipEngines().isEmpty()
                || target.getShield() != null || target.getPhaseCloak() != null || target.getSystem() != null;
    }

    static boolean hasExoticIce(ShipAPI target) {
        return isOmega(target) || hasConvictionFirewall(target);
    }

    static void rememberIce(PersonAPI attackerCaptain, ShipAPI target) {
        if (attackerCaptain != null) {
            attackerCaptain.getMemoryWithoutUpdate().set(isOmega(target) ? TRIED_ON_OMEGA_FLAG : TRIED_ON_CONVICTION_FLAG, true);
        }
    }

    private static boolean captainBouncedOffIce(PersonAPI attackerCaptain, ShipAPI target) {
        if (attackerCaptain == null) {
            return false;
        }
        if (isOmega(target) && attackerCaptain.getMemoryWithoutUpdate().contains(TRIED_ON_OMEGA_FLAG)) {
            return true;
        }
        return hasConvictionFirewall(target) && attackerCaptain.getMemoryWithoutUpdate().contains(TRIED_ON_CONVICTION_FLAG);
    }

    static boolean isOmega(ShipAPI target) {
        String hullStyle = target.getHullStyleId();
        return hullStyle != null && hullStyle.contains(OMEGA_HULL_STYLE);
    }

    private static boolean hasConvictionFirewall(ShipAPI target) {
        PersonAPI captain = target.getCaptain();
        return captain != null && captain.getStats().hasSkill(CONVICTION_FIREWALL_SKILL);
    }

    static ShipAPI findTarget(ShipAPI attacker, float range, Predicate<ShipAPI> canHack) {
        ShipAPI playerShip = Global.getCombatEngine().getPlayerShip();
        ShipAPI best = null;
        float bestScore = NO_SCORE;
        for (ShipAPI candidate : CombatQueries.shipsNear(attacker.getLocation(), range, other -> other.getOwner() != attacker.getOwner())) {
            if (Misc.getDistance(attacker.getLocation(), candidate.getLocation()) > range || !canHack.test(candidate)) {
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
        score += sizeScore(candidate.getHullSize());
        score += (IntrusionStrength.ecmRating(attacker) - IntrusionStrength.ecmRating(candidate)) * ECM_SCORE;
        if (isOrHolds(candidate, attacker.getShipTarget())) {
            score += attacker == playerShip ? PLAYER_SHIP_TARGET_SCORE : SHIP_TARGET_SCORE;
        }
        if (attacker.getOwner() == 0 && playerShip != null && playerShip.getShipTarget() != null) {
            if (isOrHolds(candidate, playerShip.getShipTarget())) {
                score *= PLAYER_TARGET_SCORE_MULT;
            }
        } else if (attacker.getOwner() == 0 && candidate.isRecentlyShotByPlayer()) {
            score *= PLAYER_TARGET_SCORE_MULT;
        }
        return score;
    }

    static float sizeScore(HullSize hullSize) {
        return SIZE_SCORE * hullSize.ordinal();
    }

    static boolean isOrHolds(ShipAPI candidate, ShipAPI target) {
        return target != null && (candidate == target || candidate.getChildModulesCopy().contains(target));
    }
}
