package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import com.fs.starfarer.api.util.Misc;
import exiledsector.compat.CombatGlow;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.defense.ArmorCells;

import java.awt.Color;
import java.util.List;

final class SacrificeListener extends ShipCombatListener implements DamageListener {

    static final String RESTORE_PERCENT_KEY = "exiledSector_sacrificeRestorePercent";
    static final String DAMAGE_TAKEN_PERCENT_KEY = "exiledSector_sacrificeDamageTakenPercent";
    static final float RANGE = 3000f;
    static final float WARD_SECONDS = 20f;
    private static final CombatGlow.Burst MEANING_GLOW = new CombatGlow.Burst(new Color(255, 225, 150), 2f, 1f, 1.2f, 2f, 0.2f, 0.8f, false);

    private boolean sacrificed;

    SacrificeListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    @Override
    public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
        if (sacrificed || target != ownerShip || ownerShip.getHitpoints() > 0f) {
            return;
        }
        sacrificed = true;
        float restorePercent = magnitude(RESTORE_PERCENT_KEY);
        float damageTakenPercent = magnitude(DAMAGE_TAKEN_PERCENT_KEY);
        for (ShipAPI ally : crewedAlliesNear(ownerShip)) {
            restore(ally, restorePercent);
            if (damageTakenPercent != 0f) {
                SacrificeWard.refresh(ally, damageTakenPercent, WARD_SECONDS);
            }
            MEANING_GLOW.play(ally.getLocation(), ally, ally.getVelocity(), ally.getCollisionRadius());
        }
    }

    static List<ShipAPI> crewedAlliesNear(ShipAPI fallen) {
        return CombatQueries.shipsWithin(fallen.getLocation(), RANGE, other -> other != fallen && isCrewedAlly(fallen, other));
    }

    static boolean isCrewedAlly(ShipAPI fallen, ShipAPI other) {
        return !other.isFighter() && !other.isShuttlePod() && CombatQueries.isAliveNotHulk(other) && CombatQueries.isAlliedShip(fallen, other)
                && !Misc.isAutomated(other);
    }

    static void restore(ShipAPI ally, float percent) {
        if (percent <= 0f) {
            return;
        }
        float share = percent / 100f;
        ally.setHitpoints(Math.min(ally.getMaxHitpoints(), ally.getHitpoints() + ally.getMaxHitpoints() * share));
        ArmorGridAPI grid = ally.getArmorGrid();
        if (grid == null) {
            return;
        }
        float maxArmorInCell = grid.getMaxArmorInCell();
        ArmorCells.update(grid, currentArmor -> Math.min(maxArmorInCell, currentArmor + maxArmorInCell * share));
        ally.syncWithArmorGridState();
    }
}
