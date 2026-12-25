package exiledsector.testkit.paper;

public record PaperTactics(float stepSeconds, float timeLimitSeconds, float openingMargin, float retreatDepth, float formationSpacing,
                           float backOffMargin, float carrierStandoff, float engagementDpsShare) {

    public static final PaperTactics DEFAULT = new PaperTactics(0.2f, 600f, 500f, 2000f, 300f, 100f, 1500f, 0.5f);

    public PaperTactics withTimeLimit(float seconds) {
        return new PaperTactics(stepSeconds, seconds, openingMargin, retreatDepth, formationSpacing, backOffMargin, carrierStandoff, engagementDpsShare);
    }

    public PaperTactics withStep(float seconds) {
        return new PaperTactics(seconds, timeLimitSeconds, openingMargin, retreatDepth, formationSpacing, backOffMargin, carrierStandoff, engagementDpsShare);
    }
}
