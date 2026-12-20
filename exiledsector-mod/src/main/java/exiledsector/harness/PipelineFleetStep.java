package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.fleets.FleetFactoryV3;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.effects.NpcFleetLeveller;
import exiledsector.skills.npc.audit.NpcFleetAudit;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.NpcInflaterAdoption;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.NpcLevelCaps;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

final class PipelineFleetStep extends CampaignStep {

    static final float DEFAULT_FLEET_POINTS = 150f;
    static final String DEFAULT_FLEET_TYPE = FleetTypes.PATROL_LARGE;
    static final String FLEET_ID_PREFIX = "harness_pipeline_";
    static final String VANILLA_NAME_PREFIX = "V-";
    static final int PLAYER_SYNC_FRAMES = 30;
    static final float NEARBY_DISTANCE = 800f;
    static final float LEVELLING_WAIT_SECONDS = 20f;
    static final float TIMEOUT_SECONDS = 60f;
    static final float ASSIGNMENT_DAYS = 1000f;
    private static final float NO_FREIGHT = 0f;

    record Options(String factionId, float fleetPoints, String fleetType, NpcBuildQuality quality, Integer level, long seed, boolean vanilla,
                   boolean asPlayerFleet, boolean hostile, boolean byCampaign) {

        Options {
            if (fleetPoints <= 0f) {
                throw new IllegalArgumentException("pipelineFleet needs fleetPoints above 0, not " + fleetPoints);
            }
            if (level != null && level < 1) {
                throw new IllegalArgumentException("pipelineFleet needs a level of at least 1, not " + level);
            }
            if (asPlayerFleet && hostile) {
                throw new IllegalArgumentException("pipelineFleet as the player fleet can't be hostile");
            }
            if (vanilla && byCampaign) {
                throw new IllegalArgumentException("pipelineFleet with vanilla autofit isn't fitted by the campaign, so it can't be byCampaign");
            }
        }

        static Options parse(JSONObject step, long defaultSeed) throws JSONException {
            String qualityName = step.optString("quality", "");
            return new Options(step.getString("faction"), (float) step.optDouble("fleetPoints", DEFAULT_FLEET_POINTS),
                    step.optString("fleetType", DEFAULT_FLEET_TYPE), qualityName.isEmpty() ? null : quality(qualityName),
                    step.has("level") ? Integer.valueOf(step.getInt("level")) : null, step.optLong("seed", defaultSeed), step.optBoolean("vanilla", false),
                    step.optBoolean("asPlayerFleet", false), step.optBoolean("hostile", false), step.optBoolean("byCampaign", false));
        }

        static NpcBuildQuality quality(String qualityName) {
            for (NpcBuildQuality quality : NpcBuildQuality.values()) {
                if (quality.name().equalsIgnoreCase(qualityName)) {
                    return quality;
                }
            }
            throw new IllegalArgumentException("pipelineFleet quality must be low, faction or elite, not \"" + qualityName + "\"");
        }

        String fleetId() {
            return FLEET_ID_PREFIX + factionId + "_" + seed + (vanilla ? "_vanilla" : "");
        }

        HarnessNpcFleet.Kind kind() {
            return vanilla ? HarnessNpcFleet.Kind.VANILLA : HarnessNpcFleet.Kind.PIPELINE;
        }

        String dataName() {
            return vanilla ? "vanillaFleet" : "pipelineFleet";
        }
    }

    private final Options options;
    private CampaignFleetAPI npcFleet;
    private float levellingStartSeconds;
    private String levelledBy;
    private PlayerFleetTransfer transfer;
    private JSONObject builtReport;
    private String builtSummary;
    private int transferFrame;

    PipelineFleetStep(Options options) {
        this.options = options;
    }

    @Override
    public String name() {
        String build = options.vanilla() ? " with vanilla autofit" : options.quality() == null ? "" : " at " + options.quality().name().toLowerCase(Locale.ROOT) + " quality";
        String placement = options.asPlayerFleet() ? " as the player fleet" : options.hostile() ? " hostile" : "";
        return "pipelineFleet of " + Math.round(options.fleetPoints()) + " FP " + options.factionId() + " " + options.fleetType() + build
                + (options.level() == null ? "" : " at level " + options.level()) + placement + " with seed " + options.seed()
                + (options.byCampaign() ? " through the campaign" : "");
    }

    @Override
    public float timeoutSeconds() {
        return TIMEOUT_SECONDS;
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) throws Throwable {
        if (transfer != null) {
            return finishTransfer(context);
        }
        if (npcFleet == null) {
            return spawn(context);
        }
        if (levelledBy == null && !isLevelled(npcFleet)) {
            if (context.seconds() - levellingStartSeconds < LEVELLING_WAIT_SECONDS) {
                return StepOutcome.running("waiting for the campaign to fit and level the fleet");
            }
            NpcFleetLeveller.ensure(npcFleet);
            levelledBy = "levelled at once after the campaign left it unfinished for " + Math.round(LEVELLING_WAIT_SECONDS) + " s";
        }
        return finishLevelledBuild(context);
    }

    private StepOutcome finishLevelledBuild(StepContext context) throws JSONException {
        String unfinished = unfinishedBuild(npcFleet);
        if (unfinished != null) {
            npcFleet.getContainingLocation().removeEntity(npcFleet);
            return StepOutcome.failed(unfinished);
        }
        return finishBuild(context, levelledBy == null ? "fitted and levelled by the campaign" : levelledBy);
    }

    private StepOutcome spawn(StepContext context) throws JSONException {
        if (Global.getSector().getFaction(options.factionId()) == null) {
            return StepOutcome.failed("no faction \"" + options.factionId() + "\"");
        }
        if (!options.vanilla() && !NpcTreeConfig.isEnabled()) {
            return StepOutcome.failed("NPC trees are switched off, so the pipeline builds nothing");
        }
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        CampaignFleetAPI createdFleet = createFleet(playerFleet);
        if (createdFleet.getFleetData().getNumMembers() == 0) {
            return StepOutcome.failed("the game made an empty " + options.factionId() + " fleet");
        }
        String wrongInflater = options.vanilla() ? keepVanillaAutofit(createdFleet) : expectPipelineInflater(createdFleet);
        if (wrongInflater != null) {
            return StepOutcome.failed(wrongInflater);
        }
        keepPassive(createdFleet);
        LocationAPI location = playerFleet.getContainingLocation();
        location.addEntity(createdFleet);
        createdFleet.setLocation(playerFleet.getLocation().x + NEARBY_DISTANCE, playerFleet.getLocation().y);
        createdFleet.addAssignment(FleetAssignment.HOLD, location.createToken(createdFleet.getLocation()), ASSIGNMENT_DAYS);
        npcFleet = createdFleet;
        levellingStartSeconds = context.seconds();
        if (options.vanilla()) {
            npcFleet.inflateIfNeeded();
            levelledBy = "fitted by vanilla autofit";
            return finishLevelledBuild(context);
        }
        if (!options.byCampaign()) {
            NpcFleetLeveller.levelAsTheSweepWould(npcFleet);
            levelledBy = "fitted and levelled in place";
            return finishLevelledBuild(context);
        }
        HarnessCampaign.unpause(Global.getSector());
        return StepOutcome.running("waiting for the campaign to fit and level the fleet");
    }

    private StepOutcome finishBuild(StepContext context, String buildPath) throws JSONException {
        builtReport = PipelineFleetReport.fleet(npcFleet, options).put("built", buildPath);
        builtSummary = summary(npcFleet) + ", " + buildPath;
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        if (!options.asPlayerFleet()) {
            behave(npcFleet, playerFleet);
            HarnessNpcFleet.remember(options.kind(), npcFleet);
            context.results().addData(options.dataName(), builtReport);
            return StepOutcome.passed(builtSummary + ", " + (options.hostile() ? "hostile" : "passive") + " beside the player fleet");
        }
        transfer = PlayerFleetTransfer.move(npcFleet, playerFleet);
        npcFleet.getContainingLocation().removeEntity(npcFleet);
        transferFrame = context.frame();
        return StepOutcome.running("waiting for the player fleet to sync");
    }

    private CampaignFleetAPI createFleet(CampaignFleetAPI playerFleet) {
        FleetParamsV3 params = new FleetParamsV3(null, playerFleet.getLocationInHyperspace(), options.factionId(), null, options.fleetType(),
                options.fleetPoints(), NO_FREIGHT, NO_FREIGHT, NO_FREIGHT, NO_FREIGHT, NO_FREIGHT, 0f);
        params.random = new Random(options.seed());
        params.ignoreMarketFleetSizeMult = true;
        params.withOfficers = true;
        CampaignFleetAPI createdFleet = FleetFactoryV3.createFleet(params);
        createdFleet.setId(options.fleetId());
        if (options.vanilla()) {
            markVanillaNames(createdFleet);
        }
        MemoryAPI fleetMemory = createdFleet.getMemoryWithoutUpdate();
        if (!options.vanilla() && options.quality() != null) {
            fleetMemory.set(NpcBuildQuality.MEMORY_KEY, options.quality().name());
        }
        if (!options.vanilla() && options.level() != null) {
            NpcLevelCaps.fixLevel(createdFleet, options.level());
        }
        return createdFleet;
    }

    static void markVanillaNames(CampaignFleetAPI vanillaFleet) {
        for (FleetMemberAPI member : vanillaFleet.getFleetData().getMembersListCopy()) {
            member.setShipName(VANILLA_NAME_PREFIX + member.getShipName());
        }
    }

    private static String expectPipelineInflater(CampaignFleetAPI createdFleet) {
        FleetInflater inflater = createdFleet.getInflater();
        if (inflater instanceof NpcFleetInflater) {
            return null;
        }
        return "the game gave the fleet " + (inflater == null ? "no inflater" : inflater.getClass().getName())
                + " instead of the Exiled Sector inflater, so it wouldn't be what players meet";
    }

    static boolean isLevelled(CampaignFleetAPI npcFleet) {
        return npcFleet.isInflated() && NpcFleetLeveller.unassessedCount(npcFleet) == 0 && !NpcFleetAudit.isDue(npcFleet);
    }

    static String unfinishedBuild(CampaignFleetAPI npcFleet) {
        if (!npcFleet.isInflated()) {
            return "the fleet never got its weapons";
        }
        int undecided = NpcFleetLeveller.unassessedCount(npcFleet);
        if (undecided > 0) {
            return undecided + " members got no tree decision";
        }
        return NpcFleetAudit.isDue(npcFleet) ? "the fleet audit never finished" : null;
    }

    private static String keepVanillaAutofit(CampaignFleetAPI createdFleet) {
        FleetInflater picked = createdFleet.getInflater();
        Object pickedParams = picked instanceof DefaultFleetInflater defaultInflater ? defaultInflater.getParams() : null;
        if (!(pickedParams instanceof DefaultFleetInflaterParams inflaterParams)) {
            return "the game gave the fleet " + (picked == null ? "no inflater" : picked.getClass().getName()) + ", which has no vanilla autofit settings";
        }
        createdFleet.setInflater(new DefaultFleetInflater(inflaterParams));
        NpcInflaterAdoption.keepVanillaInflater(createdFleet);
        Map<String, String> recordsByMemberId = NpcTreeRecords.of(createdFleet.getMemoryWithoutUpdate());
        for (FleetMemberAPI member : createdFleet.getFleetData().getMembersListCopy()) {
            recordsByMemberId.put(member.getId(), NpcTreeRecords.NOT_LEVELLED);
        }
        return null;
    }

    private static void keepPassive(CampaignFleetAPI createdFleet) {
        MemoryAPI fleetMemory = createdFleet.getMemoryWithoutUpdate();
        fleetMemory.set(MemFlags.FLEET_IGNORED_BY_OTHER_FLEETS, true);
        fleetMemory.set(MemFlags.FLEET_IGNORES_OTHER_FLEETS, true);
        fleetMemory.set(MemFlags.MEMORY_KEY_MAKE_NON_HOSTILE, true);
    }

    private void behave(CampaignFleetAPI builtFleet, CampaignFleetAPI playerFleet) {
        if (options.hostile()) {
            builtFleet.clearAssignments();
            MemoryAPI fleetMemory = builtFleet.getMemoryWithoutUpdate();
            fleetMemory.unset(MemFlags.FLEET_IGNORES_OTHER_FLEETS);
            fleetMemory.unset(MemFlags.MEMORY_KEY_MAKE_NON_HOSTILE);
            fleetMemory.set(MemFlags.MEMORY_KEY_MAKE_HOSTILE, true);
            fleetMemory.set(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE, true);
            builtFleet.addAssignment(FleetAssignment.INTERCEPT, playerFleet, ASSIGNMENT_DAYS);
        }
    }

    private String summary(CampaignFleetAPI builtFleet) throws JSONException {
        List<FleetMemberAPI> members = builtFleet.getFleetData().getMembersListCopy();
        List<String> treeSizes = new ArrayList<>();
        for (FleetMemberAPI member : members) {
            String npcTreeTag = NpcTreeTag.find(member.getVariant());
            if (npcTreeTag != null) {
                treeSizes.add(String.valueOf(NpcTreeTag.allocatedNodeCount(npcTreeTag)));
            }
        }
        String build = options.vanilla() ? "with vanilla autofit and no trees"
                : "at " + builtReport.getString("quality") + " quality, theme " + builtReport.getString("theme") + ", " + treeSizes.size()
                + " ships with trees" + (treeSizes.isEmpty() ? "" : " of " + String.join(", ", treeSizes) + " nodes");
        return "built " + members.size() + " ships of " + builtFleet.getFleetPoints() + " FP as \"" + builtFleet.getName() + "\" " + build;
    }

    private StepOutcome finishTransfer(StepContext context) throws JSONException {
        if (context.frame() - transferFrame < PLAYER_SYNC_FRAMES) {
            return StepOutcome.running("waiting for the player fleet to sync");
        }
        PlayerFleetTransfer.Verdict verdict = transfer.verify();
        builtReport.put("playerFleet", verdict.details());
        context.results().addData(options.dataName(), builtReport);
        String detail = builtSummary + ", now the player fleet" + (verdict.notes().isEmpty() ? "" : "; " + String.join("; ", verdict.notes()));
        return verdict.failures().isEmpty() ? StepOutcome.passed(detail) : StepOutcome.failed(String.join("; ", verdict.failures()) + "; " + detail);
    }
}
