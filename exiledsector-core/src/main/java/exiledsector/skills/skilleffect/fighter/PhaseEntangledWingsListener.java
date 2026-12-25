package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.skills.CombatGate;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitDamageRestorer;
import exiledsector.skills.skilleffect.HullLoss;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;

final class PhaseEntangledWingsListener implements DamageTakenModifier, DamageListener {

    static final String SHARED_PERCENT_KEY = "exiledSector_wingSharedFatePercent";
    static final String SHARE_MOD_ID = "exiledSector_wingSharedFate";
    static final float MAX_SHARED_PERCENT = 100f;
    static final float OVERLOAD_MARGIN = 1f;
    static final String SHIELDSISTER_REDIRECT_SUFFIX = "fighterDamageNullifyer";
    static final String DAMPER_FLOOR_SUFFIX = "DamperFieldFightersScript";

    private static boolean applyingSharedDamage;

    private final ShipAPI fighter;
    private final ShipAPI carrier;
    private final List<ShipAPI> recipients = new ArrayList<>();
    private final WingMemberCache wingMembers = new WingMemberCache();
    private final WholeHitArmor wholeHitArmor = new WholeHitArmor();
    private Object pendingParam;
    private DamageAPI pendingDamage;
    private float pendingRatio;
    private float pendingKeptFraction;
    private boolean pendingShieldHit;
    private boolean sharePending;

    PhaseEntangledWingsListener(ShipAPI fighter, ShipAPI carrier) {
        this.fighter = fighter;
        this.carrier = carrier;
    }

    record Split(float keptFraction, float perWingmateRatio) {
    }

    static Split split(float sharedPercent, int wingmates) {
        if (wingmates <= 0 || sharedPercent <= 0f) {
            return new Split(1f, 0f);
        }
        int wingSize = wingmates + 1;
        float sharedFraction = Math.min(sharedPercent, MAX_SHARED_PERCENT) / 100f * wingmates / wingSize;
        float keptFraction = 1f - sharedFraction;
        return new Split(keptFraction, sharedFraction / wingmates / keptFraction);
    }

    static boolean isApplyingSharedDamage() {
        return applyingSharedDamage;
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        sharePending = false;
        recipients.clear();
        float sharedPercent = FighterListenerEffect.strikecraftValue(fighter, carrier, SHARED_PERCENT_KEY);
        if (applyingSharedDamage || sharedPercent <= 0f || protectedByAnotherMod(fighter)) {
            return null;
        }
        collectRecipients(Global.getCombatEngine(), shieldHit);
        Split split = split(sharedPercent, recipients.size());
        if (split.perWingmateRatio() <= 0f) {
            return null;
        }
        damage.getModifier().modifyMult(SHARE_MOD_ID, split.keptFraction());
        if (!shieldHit && damage.getFluxComponent() > 0f) {
            HitDamageRestorer.scaleEmpForThisHit(damage, 1f / split.keptFraction(), target);
        }
        if (!shieldHit) {
            wholeHitArmor.save(fighter, point, damage);
        }
        pendingParam = param;
        pendingDamage = damage;
        pendingShieldHit = shieldHit;
        pendingRatio = split.perWingmateRatio();
        pendingKeptFraction = split.keptFraction();
        sharePending = true;
        return SHARE_MOD_ID;
    }

    static boolean tooBigToShare(float wholeHit, float fighterMaximum) {
        return wholeHit > 0f && wholeHit >= fighterMaximum;
    }

    @Override
    public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
        if (!sharePending) {
            return;
        }
        sharePending = false;
        if (fighter.getParamAboutToApplyDamage() == pendingParam) {
            CombatEngineAPI engine = Global.getCombatEngine();
            if (pendingShieldHit) {
                shareFlux(result.getDamageToShields(), engine);
            } else {
                float wholeHull = wholeHitArmor.wholeHitHull(fighter, pendingDamage, source, result, pendingKeptFraction);
                shareHull(result.getDamageToHull(), wholeHull, CombatQueries.attackingShip(source, pendingParam), engine);
            }
        }
        recipients.clear();
        pendingParam = null;
        pendingDamage = null;
    }

    private void collectRecipients(CombatEngineAPI engine, boolean shieldHit) {
        List<ShipAPI> members = wingMembers.membersOf(fighter, engine);
        for (int i = 0; i < members.size(); i++) {
            ShipAPI member = members.get(i);
            if (member != fighter && canReceive(member, engine, shieldHit)) {
                recipients.add(member);
            }
        }
    }

    private static boolean canReceive(ShipAPI member, CombatEngineAPI engine, boolean shieldHit) {
        if (!isOutWithWing(member, engine) || member.isPhased()) {
            return false;
        }
        boolean hasRoom = shieldHit ? hasShieldRoom(member) : hullDamageTakenMult(member) > 0f;
        return hasRoom && !protectedByAnotherMod(member);
    }

    static boolean isOutWithWing(ShipAPI member, CombatEngineAPI engine) {
        return canTakeDamage(member, engine) && !member.isLanding() && !member.isLiftingOff() && !member.isFinishedLanding();
    }

    private static boolean canTakeDamage(ShipAPI ship, CombatEngineAPI engine) {
        return CombatQueries.isAliveNotHulk(ship) && ship.getHitpoints() > 0f && (engine == null || engine.isEntityInPlay(ship));
    }

    static boolean protectedByAnotherMod(ShipAPI ship) {
        List<DamageTakenModifier> modifiers = ship.getListeners(DamageTakenModifier.class);
        if (modifiers == null) {
            return false;
        }
        for (int i = 0; i < modifiers.size(); i++) {
            String className = modifiers.get(i).getClass().getName();
            if (className.endsWith(SHIELDSISTER_REDIRECT_SUFFIX) || (className.endsWith(DAMPER_FLOOR_SUFFIX) && carrierSystemActive(ship))) {
                return true;
            }
        }
        return false;
    }

    private static boolean carrierSystemActive(ShipAPI ship) {
        ShipAPI carrier = CombatQueries.carrierOf(ship);
        return carrier != null && CombatGate.SYSTEM_ACTIVE.holds(carrier);
    }

    private static boolean hasShieldRoom(ShipAPI ship) {
        ShieldAPI shield = ship.getShield();
        FluxTrackerAPI flux = ship.getFluxTracker();
        return shield != null && shield.isOn() && flux != null && !flux.isOverloadedOrVenting()
                && shieldEfficiency(ship) > 0f && spareFlux(flux) > 0f;
    }

    private static float shieldEfficiency(ShipAPI ship) {
        ShieldAPI shield = ship.getShield();
        return shield == null ? 0f : shield.getFluxPerPointOfDamage() * ship.getMutableStats().getShieldDamageTakenMult().getModifiedValue();
    }

    private static float spareFlux(FluxTrackerAPI flux) {
        return Math.max(0f, flux.getMaxFlux() - flux.getCurrFlux() - OVERLOAD_MARGIN);
    }

    private static float fluxCapacity(ShipAPI ship) {
        FluxTrackerAPI flux = ship.getFluxTracker();
        return flux == null ? 0f : flux.getMaxFlux();
    }

    private static float hullDamageTakenMult(ShipAPI ship) {
        return ship.getMutableStats().getHullDamageTakenMult().getModifiedValue();
    }

    private void shareFlux(float keptFlux, CombatEngineAPI engine) {
        if (keptFlux <= 0f) {
            return;
        }
        float wholeFlux = keptFlux / pendingKeptFraction;
        float struckEfficiency = shieldEfficiency(fighter);
        float returnedFlux = 0f;
        if (tooBigToShare(wholeFlux, fluxCapacity(fighter)) || struckEfficiency <= 0f) {
            returnedFlux = wholeFlux - keptFlux;
        } else {
            float sharedDamage = keptFlux * pendingRatio / struckEfficiency;
            float wholeDamage = wholeFlux / struckEfficiency;
            float unabsorbedDamage = 0f;
            for (int i = 0; i < recipients.size(); i++) {
                unabsorbedDamage += shareFluxWith(recipients.get(i), sharedDamage, wholeDamage, engine);
            }
            returnedFlux = unabsorbedDamage * struckEfficiency;
        }
        if (returnedFlux > 0f && canTakeDamage(fighter, engine) && fighter.getFluxTracker() != null) {
            fighter.getFluxTracker().increaseFlux(returnedFlux, true);
        }
    }

    private static float shareFluxWith(ShipAPI recipient, float sharedDamage, float wholeDamage, CombatEngineAPI engine) {
        if (!canTakeDamage(recipient, engine) || !hasShieldRoom(recipient)) {
            return sharedDamage;
        }
        float recipientEfficiency = shieldEfficiency(recipient);
        if (tooBigToShare(wholeDamage * recipientEfficiency, fluxCapacity(recipient))) {
            return sharedDamage;
        }
        float wantedFlux = sharedDamage * recipientEfficiency;
        float absorbedFlux = Math.min(wantedFlux, spareFlux(recipient.getFluxTracker()));
        recipient.getFluxTracker().increaseFlux(absorbedFlux, true);
        return (wantedFlux - absorbedFlux) / recipientEfficiency;
    }

    private void shareHull(float keptHull, float wholeHull, ShipAPI attacker, CombatEngineAPI engine) {
        if (wholeHull <= 0f) {
            return;
        }
        float struckVulnerability = hullDamageTakenMult(fighter);
        float returnedHull = 0f;
        if (tooBigToShare(wholeHull, fighter.getMaxHitpoints()) || struckVulnerability <= 0f) {
            returnedHull = wholeHull - keptHull;
        } else {
            float struckShare = wholeHull * pendingKeptFraction;
            float sharedDamage = struckShare * pendingRatio / struckVulnerability;
            float wholeDamage = wholeHull / struckVulnerability;
            float unabsorbedDamage = 0f;
            for (int i = 0; i < recipients.size(); i++) {
                unabsorbedDamage += shareHullWith(recipients.get(i), sharedDamage, wholeDamage, attacker, engine);
            }
            returnedHull = struckShare - keptHull + unabsorbedDamage * struckVulnerability;
        }
        if (returnedHull > 0f && canTakeDamage(fighter, engine)) {
            damageHull(fighter, returnedHull, attacker, engine);
        }
    }

    private static float shareHullWith(ShipAPI recipient, float sharedDamage, float wholeDamage, ShipAPI attacker, CombatEngineAPI engine) {
        float recipientVulnerability = hullDamageTakenMult(recipient);
        if (recipientVulnerability <= 0f || !canTakeDamage(recipient, engine)
                || tooBigToShare(wholeDamage * recipientVulnerability, recipient.getMaxHitpoints())) {
            return sharedDamage;
        }
        damageHull(recipient, sharedDamage * recipientVulnerability, attacker, engine);
        return 0f;
    }

    private static void damageHull(ShipAPI ship, float hullDamage, ShipAPI attacker, CombatEngineAPI engine) {
        boolean wasApplying = applyingSharedDamage;
        applyingSharedDamage = true;
        try {
            HullLoss.take(ship, hullDamage, attacker, engine);
        } finally {
            applyingSharedDamage = wasApplying;
        }
    }
}
