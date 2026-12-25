package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.CombatQueries;

final class FighterOverride {

    static final float OVERLOAD_SECONDS = 1.5f;
    static final String WISP_HULL_MOD = "sotf_wisphullmod";
    private static final float SHIP_TARGET_SCORE = 1000f;
    private static final float PLAYER_SHIP_TARGET_SCORE = 99999f;
    private static final float NO_SCORE = -9999f;

    private FighterOverride() {
    }

    static boolean isValidTarget(ShipAPI attacker, ShipAPI target) {
        return target.isAlive() && target.getOwner() != attacker.getOwner() && target.isFighter() && !target.isDrone() && !target.isPhased()
                && !IntrusionTargeting.isOmega(target) && !target.getHullSpec().hasTag(Tags.MONSTER) && !target.getVariant().hasHullMod(WISP_HULL_MOD)
                && target.getWing() != null;
    }

    static ShipAPI findTarget(ShipAPI attacker, float range) {
        ShipAPI playerShip = Global.getCombatEngine().getPlayerShip();
        ShipAPI best = null;
        float bestScore = NO_SCORE;
        for (ShipAPI candidate : CombatQueries.shipsNear(attacker.getLocation(), range, other -> CombatQueries.isHostile(attacker, other))) {
            if (Misc.getDistance(attacker.getLocation(), candidate.getLocation()) > range || !canOverride(attacker, candidate)) {
                continue;
            }
            float score = range - (Misc.getDistance(attacker.getLocation(), candidate.getLocation())
                    - Misc.getTargetingRadius(attacker.getLocation(), candidate, false)) + candidate.getMaxHitpoints();
            if (attacker.getShipTarget() == candidate) {
                score += attacker == playerShip ? PLAYER_SHIP_TARGET_SCORE : SHIP_TARGET_SCORE;
            }
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    private static boolean canOverride(ShipAPI attacker, ShipAPI fighter) {
        return isValidTarget(attacker, fighter) && !fighter.getWing().isReturning(fighter) && fighter.getWing().getSourceShip() != null
                && fighter.getWing().getWingOwner() != attacker.getOwner() && fighter.getOwner() == fighter.getOriginalOwner();
    }

    static void execute(ShipAPI attacker, ShipAPI target) {
        String hacked = Translation.gameText("combat.intrusion.fighterHacked");
        for (ShipAPI fighter : target.getWing().getWingMembers()) {
            if (!fighter.isAlive()) {
                continue;
            }
            CyberwarfareBeams.strike(attacker, fighter.getLocation(), 5f, CyberwarfareBeams.HACK_COLOR);
            fighter.getEngineController().forceFlameout();
            fighter.getFluxTracker().beginOverloadWithTotalBaseDuration(OVERLOAD_SECONDS);
            CyberwarfareBeams.floaty(fighter, hacked, 0f);
        }
        Global.getSoundPlayer().playSound("system_recall_device", 1.25f, 1f, attacker.getLocation(), attacker.getVelocity());
        Global.getSoundPlayer().playSound("disabled_large", 1.25f, 2f, target.getLocation(), target.getVelocity());
    }
}
