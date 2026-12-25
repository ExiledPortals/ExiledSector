package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import exiledsector.LiveCombat;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

final class WingDeathWatch implements DamageListener {

    private final List<FighterWingAPI> wardedWings = new ArrayList<>(2);
    private final Set<ShipAPI> countedDeaths = Collections.newSetFromMap(new IdentityHashMap<>());

    static void watch(FighterWingAPI wing) {
        WingDeathWatch deathWatch = SkillEffectSupport.ensureEngineListener(WingDeathWatch.class, WingDeathWatch::new);
        if (!deathWatch.wardedWings.contains(wing)) {
            deathWatch.wardedWings.add(wing);
        }
    }

    @Override
    public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
        if (!(target instanceof ShipAPI ship) || ship.getHitpoints() > 0f || !CombatQueries.isWholeShip(ship) || !countedDeaths.add(ship)) {
            return;
        }
        float nowSeconds = LiveCombat.elapsedSeconds();
        for (FighterWingAPI wing : wardedWings) {
            if (anyMemberWithinRange(wing, ship.getLocation())) {
                WingDeathWard.ward(wing, nowSeconds);
            }
        }
    }

    static boolean anyMemberWithinRange(FighterWingAPI wing, Vector2f deathPoint) {
        for (ShipAPI strikecraft : wing.getWingMembers()) {
            if (CombatQueries.isAliveNotHulk(strikecraft) && CombatQueries.withinRadius(strikecraft.getLocation(), deathPoint, WingDeathWard.WARD_RANGE)) {
                return true;
            }
        }
        return false;
    }
}
