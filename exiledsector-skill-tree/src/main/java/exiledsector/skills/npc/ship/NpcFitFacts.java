package exiledsector.skills.npc.ship;

public record NpcFitFacts(boolean surveyed, Weights weights, float weaponFluxPerSecond, float fluxDissipation) {

    public static final NpcFitFacts NONE = new NpcFitFacts(false, Weights.NONE, 0f, 0f);
    static final float MAIN_SHARE = 0.5f;
    static final float FLUX_STRAINED_RATIO = 1.2f;
    static final float FLUX_COMFORTABLE_RATIO = 0.5f;

    public record Weights(float fitted, float projectile, float slowProjectile, float recoilSpread, float perHitWeapon, float lowHitStrength,
                          float gun, float gunAmmo, float regeneratingGun, float missile, float regeneratingMissile, float limitedAmmoMissile,
                          float unguidedMissile, float smallTurret) {

        public static final Weights NONE = new Weights(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f);
    }

    public NpcFitFacts {
        weights = weights == null ? Weights.NONE : weights;
    }

    public float projectileShare() {
        return share(weights.projectile(), weights.fitted());
    }

    public boolean slowProjectiles() {
        return projectileShare() >= MAIN_SHARE && share(weights.slowProjectile(), weights.projectile()) >= MAIN_SHARE;
    }

    public boolean noProjectiles() {
        return surveyed && weights.projectile() <= 0f;
    }

    public boolean recoilSpread() {
        return share(weights.recoilSpread(), weights.fitted()) >= MAIN_SHARE;
    }

    public boolean noRecoilSpread() {
        return surveyed && weights.recoilSpread() <= 0f;
    }

    public boolean lowHitStrength() {
        return share(weights.lowHitStrength(), weights.perHitWeapon()) >= MAIN_SHARE;
    }

    public boolean regeneratingGunAmmo() {
        return share(weights.regeneratingGun(), weights.gun()) >= MAIN_SHARE;
    }

    public boolean noGunAmmo() {
        return surveyed && weights.gunAmmo() <= 0f;
    }

    public boolean noGunAmmoRegeneration() {
        return surveyed && weights.regeneratingGun() <= 0f;
    }

    public boolean regeneratingMissiles() {
        return share(weights.regeneratingMissile(), weights.missile()) >= MAIN_SHARE;
    }

    public boolean noRegeneratingMissiles() {
        return surveyed && weights.regeneratingMissile() <= 0f;
    }

    public boolean limitedAmmoMissiles() {
        return share(weights.limitedAmmoMissile(), weights.missile()) >= MAIN_SHARE;
    }

    public boolean unguidedMissiles() {
        return share(weights.unguidedMissile(), weights.missile()) >= MAIN_SHARE;
    }

    public boolean smallTurrets() {
        return share(weights.smallTurret(), weights.fitted()) >= MAIN_SHARE;
    }

    public float weaponFluxRatio() {
        return fluxDissipation <= 0f ? 0f : weaponFluxPerSecond / fluxDissipation;
    }

    public boolean fluxStrained() {
        return surveyed && fluxDissipation > 0f && weaponFluxRatio() >= FLUX_STRAINED_RATIO;
    }

    public boolean fluxComfortable() {
        return surveyed && fluxDissipation > 0f && weaponFluxRatio() <= FLUX_COMFORTABLE_RATIO;
    }

    private static float share(float part, float whole) {
        return whole <= 0f ? 0f : part / whole;
    }
}
