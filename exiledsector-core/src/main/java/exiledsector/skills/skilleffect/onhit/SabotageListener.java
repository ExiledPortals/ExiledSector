package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.skills.skilleffect.Countdown;
import exiledsector.skills.skilleffect.PartDisableWatch;
import exiledsector.skills.skilleffect.ScaledBonus;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.movement.Maneuverability;
import exiledsector.skills.skilleffect.special.IntrusionListener;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.skills.skilleffect.weapon.WeaponStatFamily;
import org.lwjgl.util.vector.Vector2f;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

final class SabotageListener extends ShipCombatListener implements DamageDealtModifier, PartDisableWatch.Reaction, AdvanceableListener {

    static final String DAMAGE_PERCENT_KEY = "exiledSector_sabotageDamagePercent";
    static final float MANEUVERABILITY_PERCENT = 20f;
    static final float SECONDS = 3f;
    private static final String MOD_ID_PREFIX = "exiledSector_sabotage_";
    private static final ScaledBonus SABOTAGE_BONUS = new ScaledBonus(
            ScaledBonus.percent(WeaponStatFamily.DAMAGE.target(WeaponScope.ALL), DAMAGE_PERCENT_KEY),
            ScaledBonus.fixed(Maneuverability.target(), StatMode.PERCENT, MANEUVERABILITY_PERCENT));

    private final Set<ShipAPI> watchedTargets = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Countdown buff = new Countdown();

    SabotageListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
        IntrusionListener.ensureOn(ownerShip);
    }

    float remainingSeconds() {
        return buff.secondsLeft();
    }

    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (target instanceof ShipAPI targetShip && !targetShip.isFighter() && watchedTargets.add(targetShip)) {
            PartDisableWatch.watch(ownerShip, targetShip);
        }
        return null;
    }

    @Override
    public void onEnemyPartDisabled(ShipAPI enemy) {
        if (!ownerIsAliveNotHulk()) {
            return;
        }
        if (!buff.isRunning()) {
            SABOTAGE_BONUS.apply(ownerShip.getMutableStats(), modId, 1f);
        }
        buff.start(SECONDS);
    }

    @Override
    public void advance(float amount) {
        if (!buff.isRunning()) {
            return;
        }
        buff.advance(amount);
        if (!buff.isRunning()) {
            SABOTAGE_BONUS.remove(ownerShip.getMutableStats(), modId);
        }
    }
}
