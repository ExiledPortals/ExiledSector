package exiledsector.harness;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class RecordPhaseReactionsStep implements HarnessStep {

    static final float DEFAULT_COMBAT_SECONDS = 30f;
    static final float DEFAULT_REACTION_SECONDS = 1f;
    static final float EPISODE_GAP_SECONDS = 0.5f;

    enum BeamSource {
        SPLIT, DIRECT;

        static BeamSource parse(String sourceName) {
            return switch (sourceName.toLowerCase(Locale.ROOT)) {
                case "split" -> SPLIT;
                case "direct" -> DIRECT;
                default -> throw new IllegalArgumentException("recordPhaseReactions beams must be split or direct, not \"" + sourceName + "\"");
            };
        }

        static BeamSource of(BeamAPI beam) {
            ShipAPI source = beam.getSource();
            boolean fromSplitDrone = source != null && source.getHullSpec() != null
                    && RecordHelixBeamsStep.SPLIT_BEAM_DRONE_HULL_ID.equals(source.getHullSpec().getHullId());
            return fromSplitDrone ? SPLIT : DIRECT;
        }

        String label() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    record Expectations(BeamSource checkedSource, int minHits, float minReactionShare, float reactionSeconds) {

        Expectations {
            if (minHits < 0) {
                throw new IllegalArgumentException("recordPhaseReactions needs minHits of at least 0, not " + minHits);
            }
            if (minReactionShare < 0f || minReactionShare > 1f) {
                throw new IllegalArgumentException("recordPhaseReactions needs minReactionShare between 0 and 1, not " + minReactionShare);
            }
            if (!(reactionSeconds > 0f)) {
                throw new IllegalArgumentException("recordPhaseReactions needs reactionSeconds above 0, not " + reactionSeconds);
            }
        }
    }

    private static final class Episode {
        private final BeamSource beamSource;
        private final float startedAt;
        private final ShipSystemAPI.SystemState cloakState;
        private final float cloakCooldownRemaining;
        private final boolean cloakOutOfAmmo;
        private final boolean overloadedOrVenting;
        private final boolean cloakReady;
        private final float fluxLevel;
        private final float hardFluxLevel;
        private float lastHitAt;
        private float phasedAt = Float.NaN;

        private Episode(BeamSource beamSource, float startedAt, ShipAPI phaseShip) {
            this.beamSource = beamSource;
            this.startedAt = startedAt;
            this.lastHitAt = startedAt;
            ShipSystemAPI cloak = phaseShip.getPhaseCloak();
            FluxTrackerAPI flux = phaseShip.getFluxTracker();
            this.cloakState = cloak.getState();
            this.cloakCooldownRemaining = cloak.getCooldownRemaining();
            this.cloakOutOfAmmo = cloak.isOutOfAmmo();
            this.overloadedOrVenting = flux.isOverloadedOrVenting();
            this.cloakReady = cloakState == ShipSystemAPI.SystemState.IDLE && cloakCooldownRemaining <= 0f && !cloakOutOfAmmo && !overloadedOrVenting;
            this.fluxLevel = flux.getFluxLevel();
            this.hardFluxLevel = flux.getMaxFlux() > 0f ? flux.getHardFlux() / flux.getMaxFlux() : 0f;
        }

        private boolean phased() {
            return !Float.isNaN(phasedAt);
        }

        private boolean reactedWithin(float reactionSeconds) {
            return phased() && phasedAt - startedAt <= reactionSeconds;
        }

        private boolean decided(float now, float reactionSeconds) {
            return phased() || now - startedAt > reactionSeconds;
        }

        private JSONObject toJson() throws JSONException {
            JSONObject json = new JSONObject().put("beams", beamSource.label()).put("startedAt", rounded(startedAt))
                    .put("hitSeconds", rounded(lastHitAt - startedAt)).put("cloakReady", cloakReady).put("cloakState", cloakState.name())
                    .put("cloakCooldownRemaining", rounded(cloakCooldownRemaining)).put("cloakOutOfAmmo", cloakOutOfAmmo)
                    .put("overloadedOrVenting", overloadedOrVenting).put("fluxLevel", rounded(fluxLevel)).put("hardFluxLevel", rounded(hardFluxLevel));
            return phased() ? json.put("phasedAfter", rounded(phasedAt - startedAt)) : json;
        }
    }

    private final String phaseShipSelector;
    private final String dataName;
    private final float combatSeconds;
    private final Expectations expectations;
    private final List<Episode> episodes = new ArrayList<>();
    private final Map<BeamSource, Episode> openEpisodes = new EnumMap<>(BeamSource.class);
    private final Map<BeamSource, Float> secondsUnderBeams = new EnumMap<>(BeamSource.class);
    private final Map<BeamSource, Integer> peakBeams = new EnumMap<>(BeamSource.class);
    private ShipAPI phaseShip;
    private ShipAPI playerShip;
    private float startElapsed;
    private float lastSampleElapsed;
    private float secondsPhasing;

    RecordPhaseReactionsStep(String phaseShipSelector, String dataName, float combatSeconds, Expectations expectations) {
        if (!(combatSeconds > 0f)) {
            throw new IllegalArgumentException("recordPhaseReactions records for more than 0 seconds, not " + combatSeconds);
        }
        this.phaseShipSelector = phaseShipSelector;
        this.dataName = dataName;
        this.combatSeconds = combatSeconds;
        this.expectations = expectations;
    }

    @Override
    public String name() {
        return "recordPhaseReactions " + dataName + " of " + phaseShipSelector + " to " + expectations.checkedSource().label() + " beams for "
                + combatSeconds + " combat s";
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("recordPhaseReactions only works in combat; run a simulate step first");
        }
        if (phaseShip == null) {
            phaseShip = CombatShips.find(engine, phaseShipSelector);
            if (phaseShip == null) {
                return StepOutcome.running("no ship matches \"" + phaseShipSelector + "\" yet");
            }
            if (phaseShip.getPhaseCloak() == null) {
                return StepOutcome.failed(CombatShips.describe(phaseShip) + " has no phase cloak");
            }
            playerShip = engine.getPlayerShip();
            startElapsed = engine.getTotalElapsedTime(false);
            lastSampleElapsed = startElapsed;
        }
        float elapsed = engine.getTotalElapsedTime(false);
        String endReason = endReason(engine);
        if (!engine.isPaused() && endReason == null && elapsed > lastSampleElapsed) {
            sample(engine, elapsed - startElapsed, elapsed - lastSampleElapsed);
            lastSampleElapsed = elapsed;
        }
        float recorded = elapsed - startElapsed;
        if (recorded < combatSeconds && endReason == null) {
            return StepOutcome.RUNNING;
        }
        context.results().addData(dataName, toJson(recorded));
        return verdict(recorded, endReason);
    }

    private String endReason(CombatEngineAPI engine) {
        if (!fighting(engine, phaseShip)) {
            return "the phase ship left the battle";
        }
        return fighting(engine, playerShip) ? null : "the player ship left the battle";
    }

    private static boolean fighting(CombatEngineAPI engine, ShipAPI ship) {
        return ship != null && ship.isAlive() && !ship.isHulk() && engine.isEntityInPlay(ship);
    }

    private void sample(CombatEngineAPI engine, float now, float frameSeconds) {
        boolean phasing = isPhasing();
        if (phasing) {
            secondsPhasing += frameSeconds;
        }
        Map<BeamSource, Integer> beamsOnShip = beamsHitting(engine);
        for (BeamSource beamSource : BeamSource.values()) {
            int beamCount = beamsOnShip.getOrDefault(beamSource, 0);
            Episode open = openEpisodes.get(beamSource);
            if (open != null && phasing && !open.phased()) {
                open.phasedAt = now;
            }
            if (beamCount > 0) {
                secondsUnderBeams.merge(beamSource, frameSeconds, Float::sum);
                peakBeams.merge(beamSource, beamCount, Math::max);
                if (open != null) {
                    open.lastHitAt = now;
                } else if (!phasing) {
                    Episode started = new Episode(beamSource, now, phaseShip);
                    openEpisodes.put(beamSource, started);
                    episodes.add(started);
                }
            } else if (open != null && (open.phased() || now - open.lastHitAt > EPISODE_GAP_SECONDS)
                    && open.decided(now, expectations.reactionSeconds())) {
                openEpisodes.remove(beamSource);
            }
        }
    }

    private Map<BeamSource, Integer> beamsHitting(CombatEngineAPI engine) {
        Map<BeamSource, Integer> beamCounts = new EnumMap<>(BeamSource.class);
        for (BeamAPI beam : engine.getBeams()) {
            if (beam.getDamageTarget() == phaseShip) {
                beamCounts.merge(BeamSource.of(beam), 1, Integer::sum);
            }
        }
        return beamCounts;
    }

    private boolean isPhasing() {
        return phaseShip.isPhased() || phaseShip.getPhaseCloak().isOn();
    }

    private List<Episode> judgedEpisodes(BeamSource beamSource, float recorded) {
        return episodes.stream().filter(episode -> episode.beamSource == beamSource && episode.cloakReady
                && episode.decided(recorded, expectations.reactionSeconds())).toList();
    }

    private StepOutcome verdict(float recorded, String endReason) {
        List<Episode> judged = judgedEpisodes(expectations.checkedSource(), recorded);
        long reacted = judged.stream().filter(episode -> episode.reactedWithin(expectations.reactionSeconds())).count();
        float reactionShare = judged.isEmpty() ? 0f : (float) reacted / judged.size();
        String detail = String.format(Locale.ROOT, "%s phased within %.1f s on %d of %d %s-beam hits with its cloak ready over %.1f combat s, "
                        + "%.1f s under split beams, %.1f s under direct beams, %.1f s phasing%s",
                CombatShips.describe(phaseShip), expectations.reactionSeconds(), reacted, judged.size(), expectations.checkedSource().label(), recorded,
                secondsUnderBeams.getOrDefault(BeamSource.SPLIT, 0f), secondsUnderBeams.getOrDefault(BeamSource.DIRECT, 0f), secondsPhasing,
                endReason == null ? "" : ", " + endReason);
        List<String> problems = new ArrayList<>();
        if (judged.size() < expectations.minHits()) {
            problems.add("fewer than " + expectations.minHits() + " " + expectations.checkedSource().label() + "-beam hits found the cloak ready");
        }
        if (!judged.isEmpty() && reactionShare < expectations.minReactionShare()) {
            problems.add(String.format(Locale.ROOT, "it reacted to %.0f%% of them, below %.0f%%", reactionShare * 100f, expectations.minReactionShare() * 100f));
        }
        return problems.isEmpty() ? StepOutcome.passed(detail) : StepOutcome.failed(detail + "; " + String.join("; ", problems));
    }

    private JSONObject toJson(float recorded) throws JSONException {
        JSONObject summary = new JSONObject();
        for (BeamSource beamSource : BeamSource.values()) {
            List<Episode> judged = judgedEpisodes(beamSource, recorded);
            long reacted = judged.stream().filter(episode -> episode.reactedWithin(expectations.reactionSeconds())).count();
            summary.put(beamSource.label(), new JSONObject().put("secondsUnderBeams", rounded(secondsUnderBeams.getOrDefault(beamSource, 0f)))
                    .put("mostBeamsAtOnce", peakBeams.getOrDefault(beamSource, 0)).put("readyHits", judged.size()).put("phasedInTime", reacted));
        }
        JSONArray episodeList = new JSONArray();
        for (Episode episode : episodes) {
            episodeList.put(episode.toJson());
        }
        return new JSONObject().put("phaseShip", CombatShips.describe(phaseShip)).put("combatSeconds", rounded(recorded))
                .put("reactionSeconds", expectations.reactionSeconds()).put("secondsPhasing", rounded(secondsPhasing))
                .put("bySource", summary).put("hits", episodeList);
    }

    private static double rounded(float value) {
        return Math.round(value * 100f) / 100d;
    }

    @Override
    public float timeoutSeconds() {
        return Math.max(DEFAULT_TIMEOUT_SECONDS, combatSeconds * 2f + DEFAULT_TIMEOUT_SECONDS);
    }
}
