package exiledsector.harness;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.npc.grant.NpcGrantRecord;
import exiledsector.skills.npc.grant.NpcGrantSet;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.npc.grant.NpcShipGrants;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

final class PipelineFleetReport {

    static final String NONE = "none";

    private PipelineFleetReport() {
    }

    static JSONObject fleet(CampaignFleetAPI npcFleet, PipelineFleetStep.Options options) throws JSONException {
        MemoryAPI fleetMemory = npcFleet.getMemoryWithoutUpdate();
        JSONArray memberData = new JSONArray();
        List<FleetMemberAPI> members = npcFleet.getFleetData().getMembersListCopy();
        for (int index = 0; index < members.size(); index++) {
            memberData.put(member(npcFleet, members.get(index), index));
        }
        return new JSONObject().put("faction", options.factionId()).put("fleetType", options.fleetType()).put("fleetPoints", options.fleetPoints())
                .put("seed", options.seed()).put("vanilla", options.vanilla()).put("asPlayerFleet", options.asPlayerFleet())
                .put("level", options.level() == null ? "game rule" : String.valueOf(options.level())).put("fleetName", npcFleet.getName())
                .put("quality", qualityOf(fleetMemory)).put("elitePlan", elitePlanOf(fleetMemory)).put("members", memberData);
    }

    static JSONObject member(CampaignFleetAPI npcFleet, FleetMemberAPI member, int index) throws JSONException {
        MemoryAPI fleetMemory = npcFleet.getMemoryWithoutUpdate();
        ShipVariantAPI variant = member.getVariant();
        JSONObject memberJson = new JSONObject().put("index", index).put("name", member.getShipName()).put("hull", member.getHullId())
                .put("variant", variant.getHullVariantId()).put("flagship", member == npcFleet.getFlagship())
                .put("job", textOrNone(NpcShipJobs.stored(fleetMemory, member))).put("quality", qualityOf(fleetMemory)).put("elitePlan", elitePlanOf(fleetMemory));
        JSONObject fit = ShipFitSnapshot.of(variant).toJson();
        for (String key : JSONObject.getNames(fit)) {
            memberJson.put(key, fit.get(key));
        }
        memberJson.put("treeHullMods", new JSONArray(treeHullModIds(variant)));
        memberJson.put("convertedHangar", NpcConvertedHangar.carries(variant));
        memberJson.put("tree", tree(NpcTreeTag.find(variant)));
        memberJson.put("grants", grants(NpcGrants.active(fleetMemory), member.getId()));
        PersonAPI captain = member.getCaptain();
        memberJson.put("officer", captain == null || captain.isDefault() ? JSONObject.NULL : officer(captain, captain == npcFleet.getCommander()));
        memberJson.put("personalityOverride", textOrNone(member.getPersonalityOverride()));
        return memberJson;
    }

    static Object tree(String npcTreeTag) throws JSONException {
        ShipSkillData treeData = npcTreeTag == null ? null : NpcTreeTag.decode(npcTreeTag);
        if (treeData == null) {
            return JSONObject.NULL;
        }
        return new JSONObject().put("role", textOrNone(NpcTreeTag.roleId(npcTreeTag))).put("level", treeData.getLevel())
                .put("nodes", new JSONArray(new ArrayList<>(treeData.getAllocatedNodeIds()))).put("integrated", new JSONArray(treeData.getIntegratedNodeIds()))
                .put("granted", new JSONArray(treeData.getFleetGrantNodeIds()));
    }

    static JSONObject grants(NpcGrantRecord record, String memberId) throws JSONException {
        JSONObject grantsByOrigin = new JSONObject();
        for (NpcGrantSet set : record.sets()) {
            NpcShipGrants fleetWide = set.fleetWide();
            NpcShipGrants memberGrants = set.memberGrants(memberId);
            if (fleetWide.isEmpty() && memberGrants.isEmpty()) {
                continue;
            }
            Set<String> nodeIds = new LinkedHashSet<>(fleetWide.nodeIds());
            nodeIds.addAll(memberGrants.nodeIds());
            Map<String, Float> effects = new LinkedHashMap<>();
            addEffects(effects, fleetWide.effects());
            addEffects(effects, memberGrants.effects());
            Set<String> auraIds = new LinkedHashSet<>(fleetWide.auraHullItemIds());
            auraIds.addAll(memberGrants.auraHullItemIds());
            grantsByOrigin.put(set.origin().id(), new JSONObject().put("asTreeNodes", set.origin().asTreeNodes()).put("nodes", new JSONArray(nodeIds))
                    .put("effects", new JSONObject(effects)).put("auras", new JSONArray(auraIds)).put("elite", fleetWide.elite() || memberGrants.elite()));
        }
        return grantsByOrigin;
    }

    static List<String> treeNodeGrantIds(NpcGrantRecord record, String memberId) {
        Set<String> nodeIds = new LinkedHashSet<>();
        for (NpcGrantSet set : record.sets()) {
            if (set.origin().asTreeNodes()) {
                nodeIds.addAll(set.fleetWide().nodeIds());
                nodeIds.addAll(set.memberGrants(memberId).nodeIds());
            }
        }
        return List.copyOf(nodeIds);
    }

    static List<String> unshownGrants(NpcGrantRecord record, String memberId) {
        List<String> unshown = new ArrayList<>();
        for (NpcGrantSet set : record.sets()) {
            for (NpcShipGrants grants : List.of(set.fleetWide(), set.memberGrants(memberId))) {
                String origin = set.origin().id();
                if (!set.origin().asTreeNodes()) {
                    grants.nodeIds().forEach(nodeId -> unshown.add(origin + " node " + nodeId));
                }
                grants.effects().forEach((effect, magnitude) -> unshown.add(origin + " " + effect.name() + " " + magnitude));
                grants.auraHullItemIds().forEach(auraId -> unshown.add(origin + " aura " + auraId));
                if (grants.elite()) {
                    unshown.add(origin + " elite boost");
                }
            }
        }
        return unshown;
    }

    static JSONObject officer(PersonAPI officer, boolean commander) throws JSONException {
        JSONObject skills = new JSONObject();
        for (MutableCharacterStatsAPI.SkillLevelAPI skill : officer.getStats().getSkillsCopy()) {
            if (skill.getLevel() > 0f && skill.getSkill() != null) {
                skills.put(skill.getSkill().getId(), skill.getLevel());
            }
        }
        return new JSONObject().put("name", officer.getNameString()).put("commander", commander).put("level", officer.getStats().getLevel())
                .put("personality", officer.getPersonalityAPI() == null ? NONE : officer.getPersonalityAPI().getId()).put("aiCore", officer.isAICore())
                .put("skills", skills);
    }

    private static Set<String> treeHullModIds(ShipVariantAPI variant) {
        Set<String> treeHullModIds = new TreeSet<>();
        for (String hullModId : variant.getHullMods()) {
            if (!SkillTreeHullMod.ID.equals(hullModId) && ShipFitSnapshot.placedByTheTree(variant, hullModId)) {
                treeHullModIds.add(hullModId);
            }
        }
        return treeHullModIds;
    }

    private static void addEffects(Map<String, Float> effects, Map<SkillEffect, Float> granted) {
        granted.forEach((effect, magnitude) -> effects.merge(effect.name(), magnitude, Float::sum));
    }

    private static String qualityOf(MemoryAPI fleetMemory) {
        return textOrNone(fleetMemory.getString(NpcBuildQuality.MEMORY_KEY));
    }

    private static String elitePlanOf(MemoryAPI fleetMemory) {
        return textOrNone(NpcElitePlanRecord.planIdOf(fleetMemory));
    }

    private static String textOrNone(String text) {
        return text == null || text.isEmpty() ? NONE : text;
    }
}
