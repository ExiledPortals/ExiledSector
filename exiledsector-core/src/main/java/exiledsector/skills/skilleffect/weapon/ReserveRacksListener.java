package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.util.IntervalUtil;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

final class ReserveRacksListener extends ShipCombatListener implements AdvanceableListener {

    static final String RELOAD_PERCENT_KEY = "exiledSector_reserveRacksReloadPercent";

    private final IntervalUtil checkInterval = new IntervalUtil(0.2f, 0.4f);
    private final Set<WeaponAPI> reloadedLaunchers = Collections.newSetFromMap(new IdentityHashMap<>());
    private List<WeaponAPI> launchers;

    ReserveRacksListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    static boolean holdsReserve(WeaponAPI weapon) {
        return WeaponQueries.isAmmoLauncher(weapon) && weapon.getMaxAmmo() > 0;
    }

    private boolean tracks(WeaponAPI weapon) {
        return holdsReserve(weapon) || weapon.usesAmmo() && weapon.getMaxAmmo() > 0 && WeaponLocalMagnitudes.of(ownerShip, weapon, RELOAD_PERCENT_KEY) > 0f;
    }

    private float reloadPercentFor(WeaponAPI weapon) {
        return (holdsReserve(weapon) ? magnitude(RELOAD_PERCENT_KEY) : 0f) + WeaponLocalMagnitudes.of(ownerShip, weapon, RELOAD_PERCENT_KEY);
    }

    static int reloadedAmmo(int maxAmmo, float reloadPercent) {
        return Math.max(1, Math.min(maxAmmo, Math.round(maxAmmo * reloadPercent / 100f)));
    }

    @Override
    public void advance(float amount) {
        if (!ownerIsAliveNotHulk()) {
            return;
        }
        checkInterval.advance(amount);
        if (!checkInterval.intervalElapsed()) {
            return;
        }
        if (!anyMagnitude(RELOAD_PERCENT_KEY)) {
            return;
        }
        if (launchers == null) {
            launchers = WeaponQueries.matching(ownerShip, this::tracks);
        }
        for (int i = 0; i < launchers.size(); i++) {
            WeaponAPI launcher = launchers.get(i);
            float reloadPercent = launcher.getAmmo() <= 0 && !reloadedLaunchers.contains(launcher) ? reloadPercentFor(launcher) : 0f;
            if (reloadPercent > 0f && reloadedLaunchers.add(launcher)) {
                launcher.setAmmo(reloadedAmmo(launcher.getMaxAmmo(), reloadPercent));
            }
        }
    }
}
