package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import exiledsector.effectsource.NpcFleetLeveller;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.npc.build.NpcBuildRequest;
import exiledsector.skills.npc.faction.NpcHullTech;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.npc.record.NpcIntegratedNodes;
import exiledsector.skills.npc.build.NpcSkillTreeBuilder;
import exiledsector.skills.npc.faction.NpcVolumeGrants;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.npc.build.NpcTreeBuild;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.npc.weapon.NpcFitFactSurvey;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

final class NpcFleetStep extends CampaignStep {

    static final String DEFAULT_FACTION = "remnant";
    static final int DEFAULT_NODES = 40;
    static final int NO_NODE_LIMIT = -1;
    private static final float FLEET_DISTANCE = 20000f;

    record Options(String variantId, int count, String factionId, int nodes, long seed, List<String> trees, int nodeLimit, Set<String> dropNodes,
                   boolean withTrees) {

        static Options parse(JSONObject step, long defaultSeed) throws JSONException {
            return new Options(step.getString("variant"), step.optInt("count", 1), step.optString("faction", DEFAULT_FACTION),
                    step.optInt("nodes", DEFAULT_NODES), step.optLong("seed", defaultSeed), HarnessScenario.strings(step.optJSONArray("trees")),
                    step.optInt("nodeLimit", NO_NODE_LIMIT), Set.copyOf(HarnessScenario.strings(step.optJSONArray("dropNodes"))),
                    step.optBoolean("withTrees", true));
        }
    }

    private final Options options;

    NpcFleetStep(Options options) {
        HarnessScenario.requirePositive("npcFleet needs a count", options.count());
        this.options = options;
    }

    @Override
    public String name() {
        return "npcFleet of " + options.count() + " " + options.variantId() + (!options.withTrees() ? " without trees"
                : options.trees().isEmpty() ? " with seed " + options.seed() : " with given trees");
    }

    @Override
    protected StepOutcome advanceInCampaign(StepContext context) throws Throwable {
        if (!Global.getSettings().doesVariantExist(options.variantId())) {
            return StepOutcome.failed("no ship variant \"" + options.variantId() + "\"");
        }
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        CampaignFleetAPI npcFleet = Global.getFactory().createEmptyFleet(options.factionId(), "Harness NPC fleet", true);
        npcFleet.getMemoryWithoutUpdate().set(MemFlags.FLEET_IGNORES_OTHER_FLEETS, true);
        npcFleet.getMemoryWithoutUpdate().set(MemFlags.FLEET_IGNORED_BY_OTHER_FLEETS, true);
        npcFleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_NON_HOSTILE, true);
        Map<String, String> recordsByMemberId = NpcTreeRecords.of(npcFleet.getMemoryWithoutUpdate());
        JSONArray memberData = new JSONArray();
        for (int index = 0; index < options.count(); index++) {
            FleetMemberAPI member = Global.getFactory().createFleetMember(FleetMemberType.SHIP, options.variantId());
            npcFleet.getFleetData().addFleetMember(member);
            member.getRepairTracker().setCR(member.getRepairTracker().getMaxCR());
            if (!options.withTrees()) {
                memberData.put(new JSONObject().put("index", index).put("stationModules", member.getVariant().getStationModules().size()));
                continue;
            }
            long memberSeed = options.seed() + index;
            String tag = options.trees().isEmpty() ? generatedTree(npcFleet, member, memberSeed) : options.trees().get(index % options.trees().size());
            tag = trimmed(tag, options.nodeLimit(), options.dropNodes());
            recordsByMemberId.put(member.getId(), tag);
            memberData.put(new JSONObject().put("index", index).put("seed", memberSeed).put("nodes", NpcTreeTag.allocatedNodeCount(tag)).put("tree", tag)
                    .put("stationModules", member.getVariant().getStationModules().size()));
        }
        if (!options.withTrees()) {
            HarnessNpcFleet.remember(HarnessNpcFleet.Kind.NPC, npcFleet);
            context.results().addData("npcFleet", new JSONObject().put("variant", options.variantId()).put("members", memberData));
            return StepOutcome.passed("made " + options.count() + " " + options.variantId() + " without trees, outside any location so no NPC tree applies");
        }
        playerFleet.getContainingLocation().addEntity(npcFleet);
        npcFleet.setLocation(playerFleet.getLocation().x + FLEET_DISTANCE, playerFleet.getLocation().y);
        NpcFleetLeveller.ensure(npcFleet);
        playerFleet.getContainingLocation().removeEntity(npcFleet);
        HarnessNpcFleet.remember(HarnessNpcFleet.Kind.NPC, npcFleet);
        context.results().addData("npcFleet", new JSONObject().put("variant", options.variantId()).put("members", memberData));
        List<String> untreed = new ArrayList<>();
        for (FleetMemberAPI member : npcFleet.getFleetData().getMembersListCopy()) {
            if (!member.getVariant().hasHullMod(SkillTreeHullMod.ID)) {
                untreed.add(member.getId());
            }
        }
        if (!untreed.isEmpty()) {
            return StepOutcome.failed("the NPC tree wasn't applied to " + untreed.size() + " of " + options.count() + " members; are NPC trees switched off?");
        }
        return StepOutcome.passed("made " + options.count() + " " + options.variantId() + " with NPC trees of " + memberNodeCounts(memberData) + " nodes");
    }

    private String generatedTree(CampaignFleetAPI npcFleet, FleetMemberAPI member, long memberSeed) {
        Random random = new Random(memberSeed);
        NpcHullMods hullMods = NpcHullMods.of(member.getVariant());
        NpcBuildRequest request = new NpcBuildRequest(ShipProfile.of(member), NpcHullTech.of(member.getHullSpec()), hullMods,
                NpcFreedOp.of(member, hullMods), options.nodes(), SkillTypeUnlockStatus.lockedFor(null),
                member.getHullSpec().getHullId(), NpcFocus.of(options.factionId(), member.getHullSpec().getShipSystemId(), member.getHullSpec().getShipDefenseId()),
                List.of())
                .withFleetBuild(NpcFitFactSurvey.shareOf(member.getVariant()), Map.of())
                .withPersonality(Personalities.RECKLESS)
                .withHullFrame(NpcHullFrame.of(member, ShipProfile.of(member)))
                .withFittedWeapons(NpcWeaponProfiles.fittedWeaponIds(member.getVariant()), NpcBuildQuality.FACTION);
        String volume = NpcVolumeGrants.volumeOf(options.factionId());
        float levelShare = options.nodes() / (float) ShipLevelConfig.maxAllocatedNodesBesidesRoot();
        NpcVolumeGrants.Picks volumeGrants = NpcVolumeGrants.pick(volume, request, levelShare, new Random(memberSeed));
        NpcTreeBuild treeBuild = NpcSkillTreeBuilder.generate(request.withMoreGrants(volumeGrants.nodeIds()), random);
        NpcVolumeGrants.record(npcFleet, member.getId(), volume, volumeGrants.keptIn(treeBuild.shipData()::isFleetGranted));
        NpcVolumeGrants.detach(treeBuild.shipData(), volumeGrants.nodeIds());
        NpcIntegratedNodes.mark(treeBuild.shipData(), NpcIntegratedNodes.count(member, 0, random), treeBuild.integrationPriority(), random);
        return NpcTreeTag.encode(treeBuild.shipData(), treeBuild.roleId());
    }

    static String trimmed(String tag, int nodeLimit, Set<String> dropNodes) {
        if (nodeLimit < 0 && dropNodes.isEmpty()) {
            return tag;
        }
        String body = tag.substring(NpcTreeTag.PREFIX.length());
        String[] fields = body.split("\\|", -1);
        List<String> keptNodes = new ArrayList<>();
        String[] nodeEntries = fields[2].isEmpty() ? new String[0] : fields[2].split(",", -1);
        for (int index = 0; index < nodeEntries.length; index++) {
            boolean root = index == 0;
            boolean withinLimit = nodeLimit < 0 || index <= nodeLimit;
            if (root || withinLimit && !dropNodes.contains(nodeIdOf(nodeEntries[index]))) {
                keptNodes.add(nodeEntries[index]);
            }
        }
        Set<String> keptIds = new HashSet<>();
        keptNodes.forEach(entry -> keptIds.add(nodeIdOf(entry)));
        fields[2] = String.join(",", keptNodes);
        for (int index = 3; index < fields.length; index++) {
            fields[index] = keptOnly(fields[index], "integrated:", keptIds);
            fields[index] = keptOnly(fields[index], "sockets:", keptIds);
        }
        List<String> keptFields = new ArrayList<>();
        for (String field : fields) {
            if (!field.equals("integrated:") && !field.equals("sockets:")) {
                keptFields.add(field);
            }
        }
        return NpcTreeTag.PREFIX + String.join("|", keptFields);
    }

    private static String keptOnly(String field, String marker, Set<String> keptIds) {
        if (!field.startsWith(marker)) {
            return field;
        }
        List<String> kept = new ArrayList<>();
        for (String entry : field.substring(marker.length()).split(",")) {
            if (keptIds.contains(nodeIdOf(entry))) {
                kept.add(entry);
            }
        }
        return marker + String.join(",", kept);
    }

    private static String nodeIdOf(String entry) {
        int separator = entry.indexOf('=');
        return separator < 0 ? entry : entry.substring(0, separator);
    }

    private static String memberNodeCounts(JSONArray memberData) throws JSONException {
        List<String> counts = new ArrayList<>();
        for (int index = 0; index < memberData.length(); index++) {
            counts.add(String.valueOf(memberData.getJSONObject(index).getInt("nodes")));
        }
        return String.join(", ", counts);
    }
}
