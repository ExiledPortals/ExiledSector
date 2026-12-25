package exiledsector.testkit.paper;

final class PaperWeaponState {

    enum Stage {
        READY,
        CHARGING,
        BURST,
        ACTIVE,
        COOLDOWN
    }

    final PaperWeapon weapon;
    Stage stage = Stage.READY;
    float stageLeft;
    int shotsLeft;
    int ammo;
    float beamClock;
    float activeElapsed;
    private float regenProgress;

    PaperWeaponState(PaperWeapon weapon) {
        this.weapon = weapon;
        this.ammo = weapon.ammo().max();
    }

    boolean hasAmmoFor(int rounds) {
        return !weapon.ammo().limited() || ammo >= rounds;
    }

    void spend(int rounds) {
        if (weapon.ammo().limited()) {
            ammo -= rounds;
        }
    }

    void refill() {
        ammo = weapon.ammo().max();
    }

    boolean outOfAmmoForGood() {
        return weapon.ammo().limited() && !weapon.ammo().regenerates() && ammo <= 0;
    }

    void regenerate(float seconds) {
        PaperWeapon.Ammo ammoSpec = weapon.ammo();
        if (!ammoSpec.regenerates() || ammo >= ammoSpec.max()) {
            regenProgress = 0f;
            return;
        }
        float secondsPerReload = ammoSpec.reloadSize() / ammoSpec.regenPerSecond();
        regenProgress += seconds;
        while (regenProgress > secondsPerReload && ammo < ammoSpec.max()) {
            regenProgress -= secondsPerReload;
            ammo = Math.min(ammoSpec.max(), ammo + ammoSpec.reloadSize());
        }
    }

    float timeScale() {
        if (stage == Stage.ACTIVE) {
            return 1f;
        }
        float rof = weapon.rofMult();
        if (rof <= 1f) {
            return rof;
        }
        float segment = segmentSeconds();
        return segment / rof < PaperRules.MIN_REFIRE_DELAY ? Math.max(1f, segment / PaperRules.MIN_REFIRE_DELAY) : rof;
    }

    private float segmentSeconds() {
        if (weapon.firing() instanceof PaperWeapon.Projectile projectile) {
            return stage == Stage.BURST ? projectile.burstDelay() : projectile.refireDelay() + projectile.chargeTime();
        }
        if (weapon.firing() instanceof PaperWeapon.BurstBeam burstBeam) {
            return burstBeam.cooldown();
        }
        return 0f;
    }
}
