package exiledsector.testkit.paper;

public record PaperBattleResult(PaperSideTally first, PaperSideTally second, float seconds, boolean timedOut) {

    public static final float EVEN_SCORE = 0.5f;

    public float firstScore() {
        float lost = first.lostPoints() + second.lostPoints();
        return lost <= 0f ? EVEN_SCORE : second.lostPoints() / lost;
    }

    public float firstExchangeRatio() {
        return first.lostPoints() <= 0f ? Float.POSITIVE_INFINITY : second.lostPoints() / first.lostPoints();
    }
}
