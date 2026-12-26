package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import exiledsector.combat.CombatData;
import exiledsector.combat.ExpiringStacks;
import exiledsector.combat.LiveCombat;
import exiledsector.skills.skilleffect.DamagePercentListener;

final class WingLossDamageListener extends DamagePercentListener implements DamageListener {

    static final float LOSS_SECONDS = 15f;
    static final float MAX_DAMAGE_PERCENT = 15f;
    static final int MAX_COUNTED_LOSSES = 20;
    private static final String MOD_ID_PREFIX = "exiledSector_unlockedLpcWingLoss_";
    private static final String WING_DATA_KEY = "exiledSector_unlockedLpcWingLosses";

    private final ExpiringStacks wingLosses;
    private final float percentPerLoss;
    private boolean lossCounted;

    WingLossDamageListener(ShipAPI strikecraft, ShipAPI carrier, float percentPerLoss) {
        super(strikecraft, carrier, MOD_ID_PREFIX);
        this.wingLosses = CombatData.getOrCreate(strikecraft.getWing(), WING_DATA_KEY, ExpiringStacks.class,
                () -> new ExpiringStacks(MAX_COUNTED_LOSSES, LOSS_SECONDS));
        this.percentPerLoss = percentPerLoss;
    }

    static StrikecraftLine line() {
        return StrikecraftLine.listener(WingLossDamageListener.class,
                (strikecraft, carrier, value) -> new WingLossDamageListener(strikecraft, carrier, value));
    }

    static float damagePercent(float percentPerLoss, int recentLosses) {
        return Math.min(MAX_DAMAGE_PERCENT, Math.max(0f, percentPerLoss) * recentLosses);
    }

    @Override
    public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
        if (lossCounted || target != ownerShip || ownerShip.getHitpoints() > 0f) {
            return;
        }
        lossCounted = true;
        wingLosses.add(LiveCombat.elapsedSeconds());
    }

    @Override
    protected float damagePercent(Object param, CombatEntityAPI target) {
        float now = LiveCombat.elapsedSeconds();
        wingLosses.dropExpired(now);
        return damagePercent(percentPerLoss, wingLosses.size());
    }
}
