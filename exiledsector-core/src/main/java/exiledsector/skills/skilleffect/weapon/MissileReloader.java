package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.persistence.CombatData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class MissileReloader {

    private static final String RELOADERS_KEY = "exiledSector_missileReloaders";

    private final WeaponAPI[] launchers;
    private final float[] baseAmmo;
    private final float[] reloadProgress;

    private MissileReloader(List<WeaponAPI> launchers) {
        this.launchers = launchers.toArray(new WeaponAPI[0]);
        this.baseAmmo = new float[this.launchers.length];
        this.reloadProgress = new float[this.launchers.length];
        for (int i = 0; i < this.launchers.length; i++) {
            baseAmmo[i] = this.launchers[i].getSpec().getMaxAmmo();
        }
    }

    static void advance(ShipAPI ship, String modId, float percentPerMinute, float amount) {
        advance(ship, modId, MissileReloader::reloads, percentPerMinute, amount);
    }

    public static void advance(ShipAPI ship, String modId, Predicate<WeaponAPI> reloaded, float percentPerMinute, float amount) {
        if (amount <= 0f || percentPerMinute <= 0f || ship.isHulk() || !ship.isAlive()) {
            return;
        }
        reloaderFor(ship, modId, reloaded).reload(amount * percentPerMinute / 100f / 60f);
    }

    static boolean reloads(WeaponAPI weapon) {
        return WeaponQueries.isAmmoLauncher(weapon) && weapon.getSpec().getAmmoPerSecond() <= 0f && weapon.getSpec().getMaxAmmo() > 0;
    }

    private static MissileReloader reloaderFor(ShipAPI ship, String modId, Predicate<WeaponAPI> reloaded) {
        Reloaders reloaders = CombatData.getOrCreate(ship, RELOADERS_KEY, Reloaders.class, Reloaders::new);
        MissileReloader reloader = reloaders.byModId.get(modId);
        if (reloader == null) {
            reloader = new MissileReloader(WeaponQueries.matching(ship, reloaded));
            reloaders.byModId.put(modId, reloader);
        }
        return reloader;
    }

    private void reload(float fractionOfBaseAmmo) {
        for (int i = 0; i < launchers.length; i++) {
            WeaponAPI launcher = launchers[i];
            int maxAmmo = launcher.getMaxAmmo();
            int ammo = launcher.getAmmo();
            if (ammo >= maxAmmo) {
                reloadProgress[i] = 0f;
                continue;
            }
            reloadProgress[i] += fractionOfBaseAmmo * baseAmmo[i];
            if (reloadProgress[i] >= 1f) {
                int rounds = (int) reloadProgress[i];
                reloadProgress[i] -= rounds;
                launcher.setAmmo(Math.min(maxAmmo, ammo + rounds));
            }
        }
    }

    private static final class Reloaders {
        private final Map<String, MissileReloader> byModId = new HashMap<>();
    }
}
