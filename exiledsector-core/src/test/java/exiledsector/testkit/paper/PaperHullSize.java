package exiledsector.testkit.paper;

public enum PaperHullSize {
    FIGHTER(10f),
    FRIGATE(4f),
    DESTROYER(6f),
    CRUISER(8f),
    CAPITAL_SHIP(10f);

    private final float baseOverloadSeconds;

    PaperHullSize(float baseOverloadSeconds) {
        this.baseOverloadSeconds = baseOverloadSeconds;
    }

    public float baseOverloadSeconds() {
        return baseOverloadSeconds;
    }
}
