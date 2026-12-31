package exiledsector.skills.npc.report;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.GameSpecs;
import exiledsector.ProjectFiles;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.testkit.paper.PaperShip;
import exiledsector.testkit.paper.PaperWeapon;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.testkit.paper.VanillaCombatData;
import exiledsector.testkit.paper.VanillaNames;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.VanillaShipData;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.plan.NpcBuildPlan;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcPlanHull;
import exiledsector.skills.npc.plan.NpcPlanSlot;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.skills.npc.plan.NpcSlots;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.plan.NpcWeightedBuildaround;
import exiledsector.skills.npc.plan.NpcBuildaround;
import exiledsector.skills.npc.plan.NpcBuildaroundFit;
import exiledsector.skills.npc.plan.NpcHullNodes;
import exiledsector.skills.npc.plan.NpcNodeFit;
import exiledsector.skills.npc.plan.NpcRequiredNode.Taking;
import exiledsector.skills.npc.plan.NpcBuildaroundShortfall;
import exiledsector.skills.npc.plan.NpcRequiredNode;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.plan.NpcPlanSlotAssignment;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.faction.NexerelinMarketFactions;
import exiledsector.skills.npc.faction.NpcFactionTech;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.level.NpcFleetRules;
import exiledsector.skills.unlock.NodeGates;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

public final class NpcSampleFleets implements AutoCloseable {

    public record Request(String planId, String factionId, String fleetType, int fleetPoints, Integer level, long seed, boolean gatesMet) {

        String memberIdPrefix(String part) {
            return String.join("_", planId, factionId, String.valueOf(fleetType), String.valueOf(fleetPoints), String.valueOf(level),
                    String.valueOf(seed), part);
        }
    }

    public static final String NO_BUILD_TAKES_THE_HULL = "no Ship Build takes this hull";
    public static final String NO_MAIN_GROUP_IN_THE_VARIANT = "its variant carries no weapons of any Ship Build's main group";
    private static final double ROUNDING = 1000d;
    private static final float ELITE_SKILL_LEVEL = 2f;
    private static final int PERCENT = 100;

    private final NpcPaperFleets fleets;
    private final VanillaNames names;
    private final NpcShipPictures pictures;
    private final Map<String, String> modNamesById;
    private final Map<String, String> modIdsByHull;

    private NpcSampleFleets(NpcPaperFleets fleets, VanillaCombatData combatData, Map<String, String> modNamesById) throws Exception {
        this.fleets = fleets;
        this.names = VanillaNames.load(combatData);
        this.pictures = new NpcShipPictures(combatData);
        this.modNamesById = Map.copyOf(modNamesById);
        this.modIdsByHull = modIdsByHull(GameContent.current());
    }

    public static boolean available() {
        return NpcPaperFleets.available();
    }

    public static NpcSampleFleets open() throws Exception {
        return open(Map.of());
    }

    public static NpcSampleFleets open(Map<String, String> modNamesById) throws Exception {
        NpcPaperFleets fleets = NpcPaperFleets.open();
        try {
            fleets.registerAllStockVariants();
            return new NpcSampleFleets(fleets, VanillaCombatData.load(), modNamesById);
        } catch (Exception | Error e) {
            fleets.close();
            throw e;
        }
    }

    private static Map<String, String> modIdsByHull(GameContent content) {
        Map<String, String> modIdsByHull = new HashMap<>();
        for (Map<String, String> row : content.csvRows(VanillaShipData.SHIP_DATA_PATH)) {
            if (!GameContent.VANILLA_SOURCE_ID.equals(GameContent.sourceOf(row))) {
                modIdsByHull.put(row.getOrDefault("id", "").trim(), GameContent.sourceOf(row));
            }
        }
        return modIdsByHull;
    }

    public JSONArray moddedFactions() throws JSONException {
        Set<String> vanillaFactionIds = new HashSet<>();
        GameContent.vanilla().factions().forEach(faction -> vanillaFactionIds.add(faction.optString("id")));
        List<String> moddedFactionIds = fleets.candidateCounts().entrySet().stream()
                .filter(factionCount -> factionCount.getValue() > 0 && !vanillaFactionIds.contains(factionCount.getKey())).map(Map.Entry::getKey).toList();
        JSONArray factions = new JSONArray();
        for (String factionId : moddedFactionIds.stream().sorted(Comparator.comparing(this::factionName, String.CASE_INSENSITIVE_ORDER)).toList()) {
            factions.put(new JSONObject().put("id", factionId).put("name", factionName(factionId)));
        }
        return factions;
    }

    public JSONArray factionTech() throws JSONException {
        Map<String, String> modIdsByFaction = GameContent.current().modIdsByFaction();
        List<String> factionIds = modIdsByFaction.keySet().stream().sorted(Comparator.comparing(this::factionName, String.CASE_INSENSITIVE_ORDER)).toList();
        Set<String> nexerelinMarketFactions = nexerelinMarketFactions();
        JSONArray factions = new JSONArray();
        for (String factionId : factionIds) {
            List<ShipHullSpecAPI> knownHulls = fleets.knownTechHulls(factionId);
            NpcFactionTech.Reading reading = NpcFactionTech.read(knownHulls);
            JSONObject shares = new JSONObject();
            for (Map.Entry<NpcTechLevel, Float> share : reading.shares().entrySet()) {
                shares.put(share.getKey().name().toLowerCase(Locale.ROOT), rounded(share.getValue()));
            }
            JSONObject faction = new JSONObject().put("id", factionId).put("name", factionName(factionId)).put("hulls", knownHulls.size())
                    .put("shares", shares).put("derived", reading.position() == null ? JSONObject.NULL : rounded(reading.position()))
                    .put("automated", NpcFleetRules.isAutomatedFaction(factionId)).put("nexerelin", nexerelinMarketFactions.contains(factionId));
            String modId = modIdsByFaction.get(factionId);
            if (!GameContent.VANILLA_SOURCE_ID.equals(modId)) {
                putModName(faction, modId);
            }
            factions.put(faction);
        }
        return factions;
    }

    private static Set<String> nexerelinMarketFactions() {
        GameContent content = GameContent.current();
        Set<String> marketFactions = new HashSet<>();
        String listPath = GameContent.dataRelative(NexerelinMarketFactions.FACTION_LIST_PATH);
        for (Map<String, String> row : content.csvRows(listPath, NexerelinMarketFactions.FACTION_COLUMN)) {
            String factionId = row.get(NexerelinMarketFactions.FACTION_COLUMN).trim();
            JSONObject nexerelinConfig = content.mergedJsonFile(GameContent.dataRelative(NexerelinMarketFactions.configPath(factionId)));
            if (NexerelinMarketFactions.isPlayable(nexerelinConfig)) {
                marketFactions.add(factionId);
            }
        }
        return marketFactions;
    }

    private String factionName(String factionId) {
        return names.factionNames().getOrDefault(factionId, factionId);
    }

    public JSONObject fleet(Request request) throws Exception {
        NpcBuildPlan buildPlan = plan(request);
        NpcElitePlan elitePlan = fleets.elitePlan(request.planId());
        NpcPaperFleets.Roster roster = fleets.rosterOf(request.factionId(), request.seed(), request.fleetPoints(), request.fleetType());
        if (roster.ships().isEmpty()) {
            throw new IllegalArgumentException("The paper fleets know no " + request.factionId() + " stock variants");
        }
        NpcPaperFleets.PipelineFleet elite = fleets.pipeline(request.factionId(), request.seed(), eliteBuildFor(request, elitePlan),
                withMemberIds(roster, request.memberIdPrefix("elite")));
        NpcPlanReport.ThemeAsk ask = elitePlan == null ? null : NpcPlanReport.ThemeAsk.of(elitePlan);
        return new JSONObject().put("elitePlanId", elite.elitePlanId() == null ? JSONObject.NULL : elite.elitePlanId())
                .put("fleet", fleetJson(elite, ask, buildPlan, factionFit(request.factionId())));
    }

    private static NpcPaperFleets.Roster withMemberIds(NpcPaperFleets.Roster roster, String memberIdPrefix) {
        return new NpcPaperFleets.Roster(roster.ships(), roster.fleetType(), memberIdPrefix);
    }

    public JSONObject slotHulls(Request request) throws Exception {
        NpcBuildPlan buildPlan = plan(request);
        FactionFit factionFit = factionFit(request.factionId());
        JSONArray slots = new JSONArray();
        for (NpcPlanSlot slot : buildPlan.slots()) {
            slots.put(slotHullsJson(slot, factionFit));
        }
        return new JSONObject().put("slots", slots);
    }

    private JSONObject slotHullsJson(NpcPlanSlot slot, FactionFit factionFit) throws JSONException {
        JSONArray qualifying = new JSONArray();
        JSONArray failing = new JSONArray();
        int admitted = 0;
        for (ShipHullSpecAPI hullSpec : factionFit.knownHulls()) {
            if (!slot.admits(NpcPlanHull.of(hullSpec))) {
                continue;
            }
            admitted++;
            String refusal = buildaroundRefusal(slot, hullSpec, factionFit);
            JSONObject hullJson = new JSONObject().put("id", hullSpec.getHullId()).put("name", names.hullName(hullSpec.getHullId()));
            if (refusal == null) {
                qualifying.put(hullJson.put("buildarounds", new JSONArray(metBuildaroundIds(slot, hullSpec, factionFit))));
            } else {
                failing.put(hullJson.put("reason", refusal));
            }
        }
        return new JSONObject().put("slot", slot.id()).put("admitted", admitted).put("qualifying", qualifying).put("failing", failing)
                .put("buildarounds", buildaroundsRulesJson(slot, factionFit));
    }

    private JSONArray buildaroundsRulesJson(NpcPlanSlot slot, FactionFit factionFit) throws JSONException {
        JSONArray buildarounds = new JSONArray();
        for (NpcWeightedBuildaround weighted : slot.buildarounds()) {
            buildarounds.put(buildaroundRulesJson(weighted.buildaround(), factionFit).put("weight", rounded(weighted.weight())));
        }
        return buildarounds;
    }

    private static List<String> metBuildaroundIds(NpcPlanSlot slot, ShipHullSpecAPI hullSpec, FactionFit factionFit) {
        return slot.buildarounds().stream().map(NpcWeightedBuildaround::buildaround)
                .filter(buildaround -> factionFit.shortfall(buildaround, hullSpec) == null).map(NpcBuildaround::id).toList();
    }

    private String buildaroundRefusal(NpcPlanSlot slot, ShipHullSpecAPI hullSpec, FactionFit factionFit) {
        List<String> reasons = new ArrayList<>();
        for (NpcWeightedBuildaround weighted : slot.buildarounds()) {
            NpcBuildaroundShortfall shortfall = factionFit.shortfall(weighted.buildaround(), hullSpec);
            if (shortfall == null) {
                return null;
            }
            String reason = shortfallText(shortfall);
            reasons.add(slot.buildarounds().size() > 1 ? weighted.buildaround().id() + ": " + reason : reason);
        }
        return reasons.isEmpty() ? null : String.join("; ", reasons);
    }

    private JSONObject buildaroundRulesJson(NpcBuildaround buildaround, FactionFit factionFit) throws JSONException {
        JSONArray nodes = new JSONArray();
        for (NpcRequiredNode node : buildaround.nodes()) {
            NpcBuildaroundShortfall nodeShortfall = NpcNodeFit.treeShortfall(node);
            boolean gated = nodeShortfall != null && nodeShortfall.reason() == NpcBuildaroundShortfall.Reason.GATED_NODE;
            String volume = anchorVolumeOf(node.typeId());
            nodes.put(new JSONObject().put("id", node.typeId()).put("name", typeNames(node)).put("volume", orNull(volume))
                    .put("anchor", volume == null ? JSONObject.NULL : orNull(WormholeAnchorDefinitions.definitionIdFor(volume)))
                    .put("gate", gated ? nodeShortfall.detail() : JSONObject.NULL)
                    .put("problem", nodeShortfall == null || gated ? JSONObject.NULL : shortfallText(nodeShortfall)));
        }
        NpcBuildaroundShortfall unusable = NpcBuildaroundFit.usableShortfall(buildaround, factionFit.knownWingIds());
        return new JSONObject().put("id", buildaround.id()).put("usable", unusable == null)
                .put("unusableReason", unusable == null ? JSONObject.NULL : shortfallText(unusable)).put("nodes", nodes);
    }

    private static String typeNames(NpcRequiredNode node) {
        return String.join(" or ", node.typeIds().stream().map(NpcSampleFleets::typeName).toList());
    }

    private static String anchorVolumeOf(String typeId) {
        String volume = null;
        for (SkillNode node : SkillTree.topology().sortedById()) {
            if (!node.getType().getId().equals(typeId)) {
                continue;
            }
            if (WormholeAnchorDefinitions.definitionIdFor(node.getVolume()) == null) {
                return null;
            }
            if (volume == null) {
                volume = node.getVolume();
            }
        }
        return volume;
    }

    private String shortfallText(NpcBuildaroundShortfall shortfall) {
        String subjectId = shortfall.subjectId();
        return switch (shortfall.reason()) {
            case MISSING_NODE -> "no node type " + subjectId;
            case LOCKED_NODE -> typeName(subjectId) + " is a locked wormhole node";
            case GATED_NODE -> typeName(subjectId) + " waits for the " + shortfall.detail() + " gate";
            case NOT_IN_TREE -> typeName(subjectId) + " has no open node in the tree";
            case NOT_INTEGRABLE -> typeName(subjectId) + " can't be integrated";
            case UNKNOWN_WING -> "no wing " + subjectId;
            case SPLASH_EXCLUDED_WING -> "the faction doesn't know " + names.wingName(subjectId);
            case HULL_SIZE_NOT_ALLOWED -> "only for " + shortfall.detail() + " hulls";
            case NODE_NOT_ALLOWED -> refusalText(typeName(subjectId), shortfall.detail());
            case UNREACHABLE_NODE -> subjectId == null ? "can't reach the required nodes together" : "can't reach " + typeName(subjectId);
            case TOO_MANY_NODES -> "needs " + Math.round(shortfall.value()) + " nodes, " + Math.round(shortfall.needed()) + " allowed";
            case NO_ROLE_WING -> "the faction knows no " + subjectId.toLowerCase(Locale.ROOT) + " wing";
            case NO_FREE_BAY -> "needs " + Math.round(shortfall.needed()) + " free bays, has " + Math.round(shortfall.value());
            case WEAPON_SHARE -> "mounts can't hold " + subjectId + " \u2265 " + percent(shortfall.needed()) + " (best " + percent(shortfall.value()) + ")";
        };
    }

    private static String refusalText(String nodeName, String detail) {
        return switch (detail) {
            case NpcBuildaroundShortfall.CAPITAL -> nodeName + " not allowed on capitals";
            case NpcBuildaroundShortfall.CARRIER -> nodeName + " not allowed on carriers";
            case NpcBuildaroundShortfall.NO_HANGAR_CONVERSION -> nodeName + " not possible on this hull";
            case NpcBuildaroundShortfall.HEAVY_ARMOR_AS_GOOD -> nodeName + " gives no more armor than Heavy Armor here";
            case NpcBuildaroundShortfall.AI_SUBSYSTEM -> nodeName + " is an AI subsystem";
            default -> nodeName + " not allowed: " + detail;
        };
    }

    private static String percent(float share) {
        return Math.round(share * PERCENT) + "%";
    }

    private static String typeName(String typeId) {
        SkillType type = typeId == null ? null : SkillTree.getType(typeId);
        return type == null ? String.valueOf(typeId) : type.getDisplayName();
    }

    private record FactionFit(List<ShipHullSpecAPI> knownHulls, List<WeaponSpecAPI> palette, Set<String> knownWingIds) {

        NpcBuildaroundShortfall shortfall(NpcBuildaround buildaround, ShipHullSpecAPI hullSpec) {
            return NpcBuildaroundFit.shortfall(buildaround, hullSpec, palette, knownWingIds);
        }
    }

    private FactionFit factionFit(String factionId) {
        List<ShipHullSpecAPI> knownHulls = fleets.knownCombatHulls(factionId).stream()
                .sorted(Comparator.comparing((ShipHullSpecAPI hullSpec) -> names.hullName(hullSpec.getHullId()), String.CASE_INSENSITIVE_ORDER)).toList();
        return new FactionFit(knownHulls, fleets.palette(factionId), fleets.knownWings(factionId));
    }

    private static NpcBuildPlan plan(Request request) throws Exception {
        WormholeAnchorDefinitions.register(ProjectFiles.csvRows(WormholeAnchorDefinitions.DATA_PATH));
        NodeGates.register(request.gatesMet() ? new JSONObject() : ProjectFiles.readJson(ProjectFiles.gameFile(NodeGates.DATA_PATH)));
        NpcShipBuilds.register(ProjectFiles.csvRows(NpcShipBuilds.DATA_PATH));
        NpcBuildarounds.register(ProjectFiles.csvRows(NpcBuildarounds.DATA_PATH));
        NpcSlots.register(ProjectFiles.csvRows(NpcSlots.DATA_PATH));
        NpcBuildPlans.register(ProjectFiles.csvRows(NpcBuildPlans.DATA_PATH));
        NpcBuildPlan plan = NpcBuildPlans.byId(request.planId());
        if (plan == null) {
            throw new IllegalArgumentException("npc_build_plans.csv has no plan " + request.planId());
        }
        return plan;
    }

    private static NpcPaperFleets.Build eliteBuildFor(Request request, NpcElitePlan elitePlan) {
        NpcPaperFleets.Build build = withLevel(request, NpcPaperFleets.Build.of(NpcBuildQuality.UNCAPPED));
        return elitePlan == null ? build : build.withElitePlan(elitePlan.id());
    }

    private static NpcPaperFleets.Build withLevel(Request request, NpcPaperFleets.Build build) {
        return request.level() == null ? build : build.withNodes(request.level());
    }


    private JSONObject fleetJson(NpcPaperFleets.PipelineFleet fleet, NpcPlanReport.ThemeAsk ask, NpcBuildPlan buildPlan, FactionFit factionFit)
            throws JSONException {
        NpcPlanReport.FleetCohesion cohesion = NpcPlanReport.FleetCohesion.of(fleet, ask);
        Map<NpcWeaponFamily, Float> dpByGroup = new EnumMap<>(NpcWeaponFamily.class);
        JSONArray ships = new JSONArray();
        for (int index = 0; index < fleet.ships().size(); index++) {
            PaperShip ship = fleet.ships().get(index);
            NpcPaperFleets.ShipOrdnance ordnance = fleet.ordnanceByShip().get(ship.name());
            NpcWeaponFamily dominant = ordnance.plan().plan().dominant();
            if (dominant != null) {
                dpByGroup.merge(dominant, ordnance.plan().deploymentPoints(), Float::sum);
            }
            ships.put(shipJson(ship, ordnance, buildPlan, factionFit));
        }
        JSONObject dpByGroupJson = new JSONObject();
        for (Map.Entry<NpcWeaponFamily, Float> groupDp : dpByGroup.entrySet()) {
            dpByGroupJson.put(groupDp.getKey().tag(), rounded(groupDp.getValue()));
        }
        return new JSONObject().put("realised", finite(cohesion.realised())).put("concentration", finite(cohesion.concentration()))
                .put("concentratedGroup", cohesion.concentratedFamily() == null ? JSONObject.NULL : cohesion.concentratedFamily().tag())
                .put("dpByGroup", dpByGroupJson).put("ships", ships);
    }

    private JSONObject shipJson(PaperShip ship, NpcPaperFleets.ShipOrdnance ordnance, NpcBuildPlan buildPlan, FactionFit factionFit) throws JSONException {
        ShipHullSpecAPI hullSpec = fleets.hullSpec(ship.hullId());
        NpcPlanFacts facts = ordnance.plan();
        List<PaperWeapon> cardWeapons = new ArrayList<>(facts.weapons());
        cardWeapons.addAll(ordnance.moduleWeapons());
        NpcSlotBuild slot = facts.slot();
        NpcWeaponFamily dominant = facts.plan().dominant();
        JSONObject shipJson = new JSONObject()
                .put("name", ship.name())
                .put("hullId", ship.hullId())
                .put("hullName", names.hullName(ship.hullId()))
                .put("hullSize", hullSpec.getHullSize().name())
                .put("dp", rounded(facts.deploymentPoints()))
                .put("officerLevel", facts.officerLevel())
                .put("personality", orNull(facts.personalityId()))
                .put("role", orNull(facts.roleId()))
                .put("job", orNull(facts.jobId()))
                .put("safetyOverrides", runsSafetyOverrides(ordnance))
                .put("convertedHangar", ordnance.hullMods().contains(HullMods.CONVERTED_HANGAR))
                .put("weapons", weaponsJson(cardWeapons))
                .put("wings", wingsJson(facts.wingIds()))
                .put("picture", orNull(pictures.pictureOf(ship.hullId(), ordnance.weaponIdsBySlot(), facts.wingIds())))
                .put("nodes", nodesJson(facts.nodes()))
                .put("officerSkills", officerSkillsJson(facts.officerSkills()))
                .put("mainGroup", dominant == null ? JSONObject.NULL : dominant.tag())
                .put("dedication", finite(facts.plan().dedication()))
                .put("withComplement", finite(facts.plan().withComplement()))
                .put("statAmplification", finite(facts.statAmplification()))
                .put("tagAmplification", finite(facts.tagAmplification()))
                .put("statSpill", finite(facts.statSpill()))
                .put("tagSpill", finite(facts.tagSpill()))
                .put("rangeCoherence", finite(facts.rangeCoherence()))
                .put("officerFit", finite(facts.officerFit()))
                .put("slot", slot == null ? JSONObject.NULL : slot.slotId())
                .put("build", slot == null ? JSONObject.NULL : slot.buildId())
                .put("buildaround", buildaroundJson(slot, hullSpec, facts))
                .put("slotScore", slot == null ? 0d : rounded(NpcPlanSlotAssignment.score(slot.slot(), ordnance.planHull())))
                .put("matchesSlot", slot != null && dominant == slot.mainGroup());
        if (slot == null) {
            shipJson.put("unslottedReasons", unslottedReasonsJson(buildPlan, hullSpec, ordnance.planHull(), factionFit));
        }
        putModName(shipJson, modIdsByHull.get(ship.hullId()));
        if (cardWeapons.stream().anyMatch(weapon -> scriptedModWeapon(weapon.id()))) {
            shipJson.put("scriptedWeapons", true);
        }
        List<String> unrunHullModNames = fleets.unrunBuiltInHullModNames(ship.hullId());
        if (!unrunHullModNames.isEmpty()) {
            shipJson.put("unrunHullMods", new JSONArray(unrunHullModNames));
        }
        return shipJson;
    }

    private JSONArray unslottedReasonsJson(NpcBuildPlan buildPlan, ShipHullSpecAPI hullSpec, NpcPlanHull planHull, FactionFit factionFit)
            throws JSONException {
        JSONArray reasons = new JSONArray();
        for (NpcPlanSlot slot : buildPlan.slots()) {
            String reason;
            if (!slot.admits(NpcPlanHull.of(hullSpec))) {
                reason = NO_BUILD_TAKES_THE_HULL;
            } else if (!slot.admits(planHull)) {
                reason = NO_MAIN_GROUP_IN_THE_VARIANT;
            } else {
                reason = buildaroundRefusal(slot, hullSpec, factionFit);
            }
            if (reason == null) {
                reason = "no room left";
            }
            reasons.put(new JSONObject().put("slot", slot.id()).put("reason", reason));
        }
        return reasons;
    }

    private void putModName(JSONObject json, String modId) throws JSONException {
        if (modId != null) {
            json.put("mod", modNamesById.getOrDefault(modId, modId));
        }
    }

    private boolean scriptedModWeapon(String weaponId) {
        return fleets.fromMod(weaponId) && fleets.scripted(weaponId);
    }

    private static boolean runsSafetyOverrides(NpcPaperFleets.ShipOrdnance ordnance) {
        return ordnance.hullMods().contains(HullMods.SAFETYOVERRIDES)
                || ordnance.plan().nodes().stream().anyMatch(node -> NpcSafetyOverrides.isSafetyOverrides(SkillTree.getType(node.typeId())));
    }

    private JSONArray weaponsJson(List<PaperWeapon> weapons) throws JSONException {
        JSONArray weaponsJson = new JSONArray();
        List<PaperWeapon> ordered = weapons.stream().sorted(Comparator.comparing((PaperWeapon weapon) -> NpcOffence.counts(weapon) ? 0 : 1)
                .thenComparing(weapon -> NpcOffence.familyOf(weapon).ordinal()).thenComparing(PaperWeapon::id)).toList();
        for (PaperWeapon weapon : ordered) {
            JSONObject weaponJson = new JSONObject().put("id", weapon.id()).put("name", names.weaponName(weapon.id())).put("range", Math.round(weapon.range()))
                    .put("group", NpcOffence.familyOf(weapon).tag()).put("pointDefense", !NpcOffence.counts(weapon));
            putModName(weaponJson, fleets.sourceModOf(weapon.id()));
            if (scriptedModWeapon(weapon.id())) {
                weaponJson.put("scripted", true);
            }
            weaponsJson.put(weaponJson);
        }
        return weaponsJson;
    }

    private JSONArray wingsJson(List<String> wingIds) throws JSONException {
        JSONArray wingsJson = new JSONArray();
        for (String wingId : wingIds) {
            wingsJson.put(new JSONObject().put("id", wingId).put("name", names.wingName(wingId)));
        }
        return wingsJson;
    }

    private Object buildaroundJson(NpcSlotBuild slot, ShipHullSpecAPI hullSpec, NpcPlanFacts facts) throws JSONException {
        if (slot == null || !slot.hasBuildaround()) {
            return JSONObject.NULL;
        }
        NpcBuildaround buildaround = slot.buildaround();
        Map<String, Integer> takenCountByTypeId = new HashMap<>();
        Set<String> integratedTypeIds = new HashSet<>();
        for (NpcPlanFacts.NodeLine node : facts.nodes()) {
            takenCountByTypeId.merge(node.typeId(), 1, Integer::sum);
            if (node.integrated()) {
                integratedTypeIds.add(node.typeId());
            }
        }
        Map<Taking, List<NpcRequiredNode>> applyingNodesByTaking = new EnumMap<>(Taking.class);
        applyingNodesByTaking.put(Taking.REQUIRED, NpcHullNodes.required(buildaround, hullSpec));
        for (Taking taking : EnumSet.complementOf(EnumSet.of(Taking.REQUIRED))) {
            applyingNodesByTaking.put(taking, NpcHullNodes.listed(buildaround, hullSpec, taking));
        }
        boolean met = true;
        JSONArray nodes = new JSONArray();
        for (NpcRequiredNode node : buildaround.nodes()) {
            List<NpcRequiredNode> applying = applyingNodesByTaking.get(node.taking()).stream()
                    .filter(applyingNode -> node.typeIds().contains(applyingNode.typeId())).toList();
            int needed = applying.size();
            String typeId = applying.isEmpty() ? node.typeId() : applying.get(0).typeId();
            int takenCount = node.typeIds().stream().mapToInt(listedTypeId -> takenCountByTypeId.getOrDefault(listedTypeId, 0)).sum();
            boolean taken = takenCount >= Math.max(1, needed);
            boolean applies = needed > 0 && (node.taking() != Taking.CONDITIONAL || taken);
            met &= node.taking() != Taking.REQUIRED || needed == 0 || taken;
            nodes.put(new JSONObject().put("id", typeId).put("name", needed > 0 ? typeName(typeId) : typeNames(node)).put("applies", applies)
                    .put("taken", taken)
                    .put("needed", needed).put("takenCount", takenCount).put("arcTarget", node.hasArcTarget() ? node.arcTarget() : JSONObject.NULL)
                    .put("chance", node.taking() == Taking.SOMETIMES ? node.chance() : JSONObject.NULL)
                    .put("optional", node.taking() == Taking.OPTIONAL)
                    .put("ifEligible", node.ifEligible()).put("integrated", node.integrated())
                    .put("integratedOnShip", node.typeIds().stream().anyMatch(integratedTypeIds::contains)));
        }
        JSONArray wings = new JSONArray();
        List<String> wantedWingIds = buildaround.wings().wingIds();
        for (String wingId : wantedWingIds) {
            boolean everyBay = wingId.equals(buildaround.wings().everyBayWingId());
            int needed = everyBay ? NpcBuildaroundFit.freeBays(hullSpec) - wantedWingIds.size() + 1 : 1;
            int carried = Collections.frequency(facts.wingIds(), wingId);
            boolean present = carried >= needed;
            met &= present;
            wings.put(new JSONObject().put("id", wingId).put("name", names.wingName(wingId)).put("present", present).put("everyBay", everyBay)
                    .put("needed", needed).put("carried", carried));
        }
        List<WeaponSpecAPI> fitted = facts.weapons().stream().map(weapon -> GameSpecs.weaponOrNull(weapon.id())).filter(Objects::nonNull).toList();
        JSONArray weaponRules = new JSONArray();
        for (NpcWeaponRule rule : buildaround.weaponRules().rules()) {
            boolean ruleMet = rule.metBy(fitted);
            met &= ruleMet;
            weaponRules.put(new JSONObject().put("rule", rule.text()).put("share", rounded(rule.shareIn(fitted))).put("met", ruleMet));
        }
        JSONArray officerSkills = new JSONArray();
        boolean hasOfficer = !facts.officerSkills().isEmpty();
        for (String skillId : buildaround.officerSkillIds()) {
            boolean present = facts.officerSkills().containsKey(skillId);
            met &= !hasOfficer || present;
            officerSkills.put(new JSONObject().put("id", skillId).put("name", names.officerSkillName(skillId)).put("present", present));
        }
        return new JSONObject().put("id", buildaround.id()).put("met", met).put("nodes", nodes).put("wings", wings).put("weaponRules", weaponRules)
                .put("officerSkills", officerSkills).put("affinity", tagOf(buildaround.affinity())).put("root", tagOf(buildaround.root()))
                .put("wingRole", buildaround.wings().role() == null ? JSONObject.NULL : buildaround.wings().role().name().toLowerCase(Locale.ROOT));
    }

    private static Object tagOf(NpcTechLevel techLevel) {
        return techLevel == null ? JSONObject.NULL : techLevel.tag();
    }

    private static JSONArray nodesJson(List<NpcPlanFacts.NodeLine> nodes) throws JSONException {
        JSONArray nodesJson = new JSONArray();
        for (NpcPlanFacts.NodeLine node : nodes) {
            SkillType type = SkillTree.getType(node.typeId());
            String tag = type == null || type.getTags().isEmpty() ? null : type.getTags().get(0);
            nodesJson.put(new JSONObject().put("id", node.typeId()).put("name", type == null ? node.typeId() : type.getDisplayName())
                    .put("tier", node.tier() == null ? SkillTier.SMALL.name() : node.tier().name()).put("charged", node.charged())
                    .put("tag", tag == null ? JSONObject.NULL : tag));
        }
        return nodesJson;
    }

    private JSONArray officerSkillsJson(Map<String, Float> officerSkills) throws JSONException {
        JSONArray skillsJson = new JSONArray();
        for (Map.Entry<String, Float> skill : new TreeMap<>(officerSkills).entrySet()) {
            skillsJson.put(new JSONObject().put("id", skill.getKey()).put("name", names.officerSkillName(skill.getKey()))
                    .put("elite", skill.getValue() >= ELITE_SKILL_LEVEL));
        }
        return skillsJson;
    }

    private static Object finite(float value) {
        return Float.isFinite(value) ? rounded(value) : JSONObject.NULL;
    }

    private static double rounded(float value) {
        return Math.round(value * ROUNDING) / ROUNDING;
    }

    private static Object orNull(Object value) {
        return value == null ? JSONObject.NULL : value;
    }

    @Override
    public void close() {
        fleets.close();
    }
}
