package exiledsector.testkit.paper;

import java.util.List;

public final class PaperPowerSearch {

    public static final float LOWEST_RATIO = 0.25f;
    public static final float HIGHEST_RATIO = 4f;
    private static final int BISECTION_STEPS = 7;

    public record Probe(float pointRatio, PaperBattleResult result) {

        float score() {
            return result.firstScore();
        }
    }

    public record BreakEven(float pointRatio, boolean clamped, Probe atBreakEven, int battles) {
    }

    private PaperPowerSearch() {
    }

    public static BreakEven breakEven(List<PaperShip> scaled, List<PaperShip> fixed, PaperTactics tactics) {
        float fixedPoints = PaperFleets.deploymentPoints(fixed);
        Probe low = probe(scaled, fixed, fixedPoints * LOWEST_RATIO, tactics);
        if (low.score() >= PaperBattleResult.EVEN_SCORE) {
            return new BreakEven(low.pointRatio(), true, low, 1);
        }
        Probe high = probe(scaled, fixed, fixedPoints * HIGHEST_RATIO, tactics);
        if (high.score() < PaperBattleResult.EVEN_SCORE) {
            return new BreakEven(high.pointRatio(), true, high, 2);
        }
        int battles = 2;
        for (int step = 0; step < BISECTION_STEPS; step++) {
            float middleRatio = (float) Math.sqrt(low.pointRatio() * high.pointRatio());
            Probe middle = probe(scaled, fixed, fixedPoints * middleRatio, tactics);
            battles++;
            if (middle.pointRatio() <= low.pointRatio() || middle.pointRatio() >= high.pointRatio()) {
                break;
            }
            if (middle.score() >= PaperBattleResult.EVEN_SCORE) {
                high = middle;
            } else {
                low = middle;
            }
        }
        return new BreakEven(interpolated(low, high), false, high, battles);
    }

    private static float interpolated(Probe low, Probe high) {
        float scoreGap = high.score() - low.score();
        if (scoreGap <= 0f) {
            return high.pointRatio();
        }
        float share = (PaperBattleResult.EVEN_SCORE - low.score()) / scoreGap;
        double logLow = Math.log(low.pointRatio());
        double logHigh = Math.log(high.pointRatio());
        return (float) Math.exp(logLow + share * (logHigh - logLow));
    }

    private static Probe probe(List<PaperShip> scaled, List<PaperShip> fixed, float scaledPoints, PaperTactics tactics) {
        List<PaperShip> scaledFleet = PaperFleets.scaledTo(scaled, scaledPoints);
        float ratio = PaperFleets.deploymentPoints(scaledFleet) / PaperFleets.deploymentPoints(fixed);
        return new Probe(ratio, PaperBattle.fight(scaledFleet, fixed, tactics));
    }
}
