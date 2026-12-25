package exiledsector.testkit.paper;

public enum PaperDamageType {
    KINETIC(2f, 0.5f, 1f),
    HIGH_EXPLOSIVE(0.5f, 2f, 1f),
    FRAGMENTATION(0.25f, 0.25f, 1f),
    ENERGY(1f, 1f, 1f),
    OTHER(1f, 1f, 1f);

    private final float shieldMult;
    private final float armourMult;
    private final float hullMult;

    PaperDamageType(float shieldMult, float armourMult, float hullMult) {
        this.shieldMult = shieldMult;
        this.armourMult = armourMult;
        this.hullMult = hullMult;
    }

    public float shieldMult() {
        return shieldMult;
    }

    public float armourMult() {
        return armourMult;
    }

    public float hullMult() {
        return hullMult;
    }
}
