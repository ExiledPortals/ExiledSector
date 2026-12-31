package exiledsector.charts.anomaly.listeningpost;

import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignEventListener.FleetDespawnReason;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.SectorEntityToken.VisibilityLevel;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.listeners.FleetEventListener;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.i18n.Translation;
import exiledsector.charts.anomaly.AnomalyRunScript;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunEffects;

import java.util.ArrayList;
import java.util.List;

public final class PostScript extends AnomalyRunScript implements FleetEventListener {

    private final String postId;
    private final List<LookoutStation> stations = new ArrayList<>();
    private String guardId;
    private String armedPostId;

    public PostScript(String runId, int tier, StarSystemAPI system, String postId) {
        super(runId, tier, system, false);
        this.postId = postId;
    }

    public static PostScript in(LocationAPI location) {
        return in(location, PostScript.class);
    }

    void add(LookoutStation station) {
        stations.add(station);
    }

    List<LookoutStation> stations() {
        return List.copyOf(stations);
    }

    public SectorEntityToken post() {
        return entity(postId);
    }

    @Override
    protected String anomalyId() {
        return ListeningPost.ANOMALY_ID;
    }

    @Override
    protected float checkDays() {
        return ListeningPostRules.CHECK_DAYS;
    }

    @Override
    protected void check(SectorAPI sector, ChartRun run, float days) {
        SectorEntityToken post = post();
        if (post != null) {
            stations.forEach(station -> station.follow(post.getLocation()));
        }
        PostState state = PostState.of(run);
        if (state == null || state.taken()) {
            return;
        }
        if (state.alarm()) {
            if (!purgeHeld(run)) {
                PostState.record(run, state.withVault(ListeningPostRules.vaultAfter(state.vaultShare(), days, purgeReduction(run))));
            }
            mergeArrivals(post);
            keepHunting(post);
            return;
        }
        if (!playerInSystem()) {
            PostState.record(run, state.withSuspicion(ListeningPostRules.suspicionAfter(state.suspicion(), false, days)));
            return;
        }
        detect(run, state, days);
    }

    void detect(ChartRun run, PostState state, float days) {
        boolean contact = false;
        boolean reported = false;
        boolean instantAlarm = DepotTuning.of(run).instantAlarm();
        for (CampaignFleetAPI lookout : livingLookouts()) {
            VisibilityLevel level = lookout.getVisibilityLevelOfPlayerFleet();
            if (level == VisibilityLevel.SENSOR_CONTACT) {
                contact = true;
            } else if (level == VisibilityLevel.COMPOSITION_DETAILS || level == VisibilityLevel.COMPOSITION_AND_FACTION_DETAILS) {
                contact = true;
                reported |= instantAlarm;
                if (!instantAlarm && Lookouts.reportDays(lookout) < 0f) {
                    Lookouts.setReportDays(lookout, ListeningPostRules.REPORT_DAYS);
                    message("chart.anomaly.listening_post.identified");
                }
            }
            float reportDays = Lookouts.reportDays(lookout);
            if (reportDays >= 0f) {
                float left = reportDays - days;
                Lookouts.setReportDays(lookout, Math.max(0f, left));
                reported |= left <= 0f;
            }
        }
        float suspicion = ListeningPostRules.suspicionAfter(state.suspicion(), contact, days);
        PostState.record(run, state.withSuspicion(suspicion));
        if (reported || suspicion >= 1f) {
            raiseAlarm(run);
        }
    }

    float reportDaysLeft() {
        float soonest = -1f;
        for (CampaignFleetAPI lookout : livingLookouts()) {
            float days = Lookouts.reportDays(lookout);
            if (days >= 0f && (soonest < 0f || days < soonest)) {
                soonest = days;
            }
        }
        return soonest;
    }

    public boolean raiseAlarm(ChartRun run) {
        PostState state = PostState.of(run);
        if (state == null || !state.quiet()) {
            return false;
        }
        PostState.record(run, state.raised());
        SectorEntityToken post = post();
        boolean hunting = DepotTuning.of(run).huntingLookouts();
        if (hunting) {
            livingLookouts().forEach(lookout -> Lookouts.hunt(lookout, huntTarget(post)));
        } else if (post != null) {
            livingLookouts().forEach(lookout -> Lookouts.gather(lookout, post));
        }
        message(hunting ? "chart.anomaly.listening_post.alarm.hunting" : "chart.anomaly.listening_post.alarm");
        return true;
    }

    private SectorEntityToken huntTarget(SectorEntityToken post) {
        CampaignFleetAPI player = PlayerFleet.orNull();
        return player != null && playerInSystem() ? player : post;
    }

    void keepHunting(SectorEntityToken post) {
        boolean playerHere = playerInSystem();
        for (CampaignFleetAPI lookout : livingLookouts()) {
            if (!Lookouts.isHunting(lookout)) {
                continue;
            }
            if (playerHere && !Lookouts.chasing(lookout)) {
                Lookouts.chase(lookout, PlayerFleet.orNull());
            } else if (!playerHere && lookout.getCurrentAssignment() == null && post != null) {
                Lookouts.search(lookout, post);
            }
        }
    }

    void mergeArrivals(SectorEntityToken post) {
        if (post == null) {
            return;
        }
        for (CampaignFleetAPI lookout : guardingLookouts()) {
            if (Misc.getDistance(lookout.getLocation(), post.getLocation()) <= ListeningPostRules.GUARD_MERGE_RANGE + post.getRadius()) {
                joinGuard(lookout, post);
            }
        }
    }

    public CampaignFleetAPI gatherDefenders() {
        SectorEntityToken post = post();
        if (post == null) {
            return defenderToEngage();
        }
        for (CampaignFleetAPI lookout : guardingLookouts()) {
            joinGuard(lookout, post);
        }
        CampaignFleetAPI station = armedPost();
        CampaignFleetAPI guard = guard();
        if (station != null && guard != null) {
            guard.setLocation(station.getLocation().x, station.getLocation().y);
        }
        return defenderToEngage();
    }

    CampaignFleetAPI defenderToEngage() {
        CampaignFleetAPI station = armedPost();
        return station != null ? station : guard();
    }

    void arm(CampaignFleetAPI station) {
        armedPostId = station == null ? null : station.getId();
    }

    public CampaignFleetAPI armedPost() {
        CampaignFleetAPI fleet = livingFleet(armedPostId);
        return fleet != null && !fleet.isEmpty() ? fleet : null;
    }

    boolean purgeHeld() {
        return purgeHeld(liveRun());
    }

    boolean purgeHeld(ChartRun run) {
        return armedPost() != null && DepotTuning.of(run).purgeHeld();
    }

    private void joinGuard(CampaignFleetAPI lookout, SectorEntityToken post) {
        CampaignFleetAPI guard = guard();
        if (guard == null) {
            Lookouts.standGuard(lookout, post);
            guardId = lookout.getId();
            return;
        }
        Lookouts.merge(lookout, guard);
    }

    public CampaignFleetAPI guard() {
        CampaignFleetAPI fleet = livingFleet(guardId);
        return fleet != null && !fleet.isEmpty() ? fleet : null;
    }

    public List<CampaignFleetAPI> livingLookouts() {
        List<CampaignFleetAPI> lookouts = new ArrayList<>();
        for (LookoutStation station : stations) {
            CampaignFleetAPI fleet = livingFleet(station.fleetId());
            if (fleet != null && !fleet.isEmpty() && Lookouts.isLookout(fleet)) {
                lookouts.add(fleet);
            }
        }
        return lookouts;
    }

    List<CampaignFleetAPI> guardingLookouts() {
        return livingLookouts().stream().filter(lookout -> !Lookouts.isHunting(lookout)).toList();
    }

    public boolean hunted() {
        return livingLookouts().stream().anyMatch(Lookouts::isHunting);
    }

    public boolean defended() {
        return lookoutsGathering() || armedPost() != null;
    }

    boolean lookoutsGathering() {
        return guard() != null || !guardingLookouts().isEmpty();
    }

    float purgeReduction(ChartRun run) {
        return ChartRunEffects.contextOf(run).anomalyPercent(ListeningPost.PURGE_KEY);
    }

    @Override
    public void reportBattleOccurred(CampaignFleetAPI fleet, CampaignFleetAPI primaryWinner, BattleAPI battle) {
        if (fleet == null || battle == null || !battle.isPlayerInvolved() || !(Lookouts.isLookout(fleet) || ArmedPost.isArmedPost(fleet)) || fleet.isEmpty()) {
            return;
        }
        ChartRun run = liveRun();
        if (run != null) {
            raiseAlarm(run);
        }
    }

    @Override
    public void reportFleetDespawnedToListener(CampaignFleetAPI fleet, FleetDespawnReason reason, Object param) {
    }

    private void message(String key) {
        tellPlayer(() -> Translation.gameText(key), Misc::getNegativeHighlightColor);
    }
}
