package exiledsector.testkit.paper;

public record PaperBonus(float percent, float flat, float mult) {

    public static final PaperBonus NONE = new PaperBonus(0f, 0f, 1f);

    public float applyTo(float base) {
        return (base + base * percent / 100f + flat) * mult;
    }
}
