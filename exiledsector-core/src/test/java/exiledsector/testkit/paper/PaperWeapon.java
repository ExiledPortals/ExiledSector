package exiledsector.testkit.paper;

public record PaperWeapon(String id, PaperWeaponType type, PaperDamageType damageType, PaperAim aim, Firing firing, float range, Ammo ammo,
                          float rofMult, Missile missile, Critical critical, boolean firesWhenInefficient) {

    public static final int UNLIMITED_AMMO = -1;

    public sealed interface Firing permits Projectile, Beam, BurstBeam {
    }

    public record Projectile(float damagePerProjectile, int projectilesPerShot, int burstSize, float chargeTime, float burstDelay,
                             float refireDelay, float fluxPerBurst) implements Firing {

        public float cycleSeconds() {
            return chargeTime + burstDelay * (burstSize - 1) + refireDelay;
        }

        public float damagePerBurst() {
            return damagePerProjectile * projectilesPerShot * burstSize;
        }
    }

    public record Beam(float damagePerSecond, float fluxPerSecond) implements Firing {
    }

    public record BurstBeam(float damagePerSecond, float chargeUp, float burstDuration, float chargeDown, float cooldown, boolean fullChargeOnly,
                            float fluxPerBurst) implements Firing {

        public float damagePerBurst() {
            float chargingSeconds = (fullChargeOnly ? 0f : chargeUp) + chargeDown;
            return damagePerSecond * (chargingSeconds * PaperRules.BEAM_CHARGE_DAMAGE_SHARE + burstDuration);
        }

        public float activeSeconds() {
            return chargeUp + burstDuration + chargeDown;
        }

        public float intensityAt(float activeElapsed) {
            if (activeElapsed < chargeUp) {
                return fullChargeOnly ? 0f : PaperRules.BEAM_CHARGE_DAMAGE_SHARE;
            }
            return activeElapsed < chargeUp + burstDuration ? 1f : PaperRules.BEAM_CHARGE_DAMAGE_SHARE;
        }
    }

    public record Ammo(int max, float regenPerSecond, int reloadSize) {

        public static final Ammo UNLIMITED = new Ammo(UNLIMITED_AMMO, 0f, 1);

        public boolean limited() {
            return max != UNLIMITED_AMMO;
        }

        public boolean regenerates() {
            return limited() && regenPerSecond > 0f;
        }
    }

    public record Missile(float hitpoints, float speed, float flightSeconds, int submunitions) {

        public float reach() {
            return speed * flightSeconds;
        }
    }

    public record Critical(float chance, float damageBonus) {

        public static final Critical NONE = new Critical(0f, 0f);

        public float expectedDamageMult() {
            return 1f + chance * damageBonus;
        }
    }

    public boolean beam() {
        return firing instanceof Beam || firing instanceof BurstBeam;
    }

    public boolean guided() {
        return missile != null;
    }

    public float nominalDps() {
        float damageMult = critical.expectedDamageMult();
        if (firing instanceof Beam beam) {
            return beam.damagePerSecond() * damageMult;
        }
        if (firing instanceof BurstBeam burstBeam) {
            return burstBeam.damagePerBurst() / (burstBeam.activeSeconds() + burstBeam.cooldown() / rofMult) * damageMult;
        }
        Projectile projectile = (Projectile) firing;
        return projectile.damagePerBurst() / Math.max(PaperRules.MIN_REFIRE_DELAY, projectile.cycleSeconds() / rofMult) * damageMult;
    }

    public float fluxPerShot() {
        if (firing instanceof Projectile projectile) {
            return projectile.fluxPerBurst();
        }
        if (firing instanceof BurstBeam burstBeam) {
            return burstBeam.fluxPerBurst();
        }
        return ((Beam) firing).fluxPerSecond();
    }

    public float fluxPerSecond() {
        if (firing instanceof Beam beam) {
            return beam.fluxPerSecond();
        }
        if (firing instanceof BurstBeam burstBeam) {
            return burstBeam.fluxPerBurst() / (burstBeam.activeSeconds() + burstBeam.cooldown() / rofMult);
        }
        Projectile projectile = (Projectile) firing;
        return projectile.fluxPerBurst() / Math.max(PaperRules.MIN_REFIRE_DELAY, projectile.cycleSeconds() / rofMult);
    }

    public float fluxPerDamage() {
        float dps = nominalDps() / critical.expectedDamageMult();
        return dps <= 0f ? 0f : fluxPerSecond() / dps;
    }

    public float sustainedDps() {
        float dps = nominalDps();
        if (!ammo.limited()) {
            return dps;
        }
        if (!ammo.regenerates()) {
            return 0f;
        }
        float damagePerRound = damagePerRound();
        return Math.min(dps, damagePerRound * ammo.regenPerSecond() * critical.expectedDamageMult());
    }

    private float damagePerRound() {
        if (firing instanceof Projectile projectile) {
            return projectile.damagePerProjectile();
        }
        if (firing instanceof BurstBeam burstBeam) {
            return burstBeam.damagePerBurst();
        }
        return ((Beam) firing).damagePerSecond();
    }
}
