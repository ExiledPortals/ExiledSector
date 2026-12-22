package exiledsector.effects;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.GameSpecs;
import exiledsector.ProjectFiles;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.Seeds;
import exiledsector.npc.combat.PaperShip;
import exiledsector.npc.combat.PaperWeapon;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.combat.VanillaCombatData;
import exiledsector.skills.npc.combat.VanillaNames;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.VanillaShipData;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.plan.NpcBuildPlan;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcPlanHull;
import exiledsector.skills.npc.plan.NpcPlanSlot;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.plan.NpcBuildaround;
import exiledsector.skills.npc.plan.NpcBuildaroundFit;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.elitefleet.NpcEliteFleets;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.plan.NpcPlanSlotAssignment;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

public final class NpcSampleFleets implements AutoCloseable {

    public record Request(String planId, String factionId, String fleetType, int fleetPoints, Integer level, long seed) {

        String memberIdPrefix(String part) {
            return String.join("_", planId, factionId, String.valueOf(fleetType), String.valueOf(fleetPoints), String.valueOf(level),
                    String.valueOf(seed), part);
        }
    }

    private static final double ROUNDING = 1000d;
    private static final float ELITE_SKILL_LEVEL = 2f;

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

    private String factionName(String factionId) {
        return names.factionNames().getOrDefault(factionId, factionId);
    }

    public JSONObject fleet(Request request) throws Exception {
        plan(request.planId());
        NpcElitePlan elitePlan = fleets.elitePlan(request.planId());
        NpcPaperFleets.Roster roster = fleets.rosterOf(request.factionId(), request.seed(), request.fleetPoints(), request.fleetType());
        if (roster.ships().isEmpty()) {
            throw new IllegalArgumentException("The paper fleets know no " + request.factionId() + " stock variants");
        }
        NpcPaperFleets.PipelineFleet elite = fleets.pipeline(request.factionId(), request.seed(), eliteBuildFor(request, elitePlan),
                withMemberIds(roster, request.memberIdPrefix("elite")));
        NpcPaperFleets.PipelineFleet plain = fleets.pipeline(request.factionId(), request.seed(), withLevel(request, NpcPaperFleets.Build.rolledLikeTheGame()),
                withMemberIds(roster, request.memberIdPrefix("plain")));
        NpcPlanReport.ThemeAsk ask = elitePlan == null ? null : NpcPlanReport.ThemeAsk.of(elitePlan);
        List<NpcSlotBuild> slotsOfElite = elite.ships().stream().map(ship -> elite.ordnanceByShip().get(ship.name()).plan().slot()).toList();
        return new JSONObject().put("elitePlanId", elite.elitePlanId() == null ? JSONObject.NULL : elite.elitePlanId())
                .put("elite", fleetJson(elite, ask, slotsOfElite)).put("plain", fleetJson(plain, ask, slotsOfElite));
    }

    private static NpcPaperFleets.Roster withMemberIds(NpcPaperFleets.Roster roster, String memberIdPrefix) {
        return new NpcPaperFleets.Roster(roster.ships(), roster.fleetType(), memberIdPrefix);
    }

    public JSONObject slotExamples(Request request, String slotId, int count) throws Exception {
        NpcBuildPlan plan = plan(request.planId());
        NpcPlanSlot slot = plan.slot(slotId);
        if (slot == null) {
            throw new IllegalArgumentException(request.planId() + " has no slot " + slotId);
        }
        Map<String, List<NpcPaperFleets.StockShip>> fittingVariantsByHull = new TreeMap<>();
        Set<String> turnedAwayHullIds = new HashSet<>();
        NpcBuildaroundFit.HullCheck hullCheck = fleets.buildaroundCheck(request.factionId());
        for (NpcPaperFleets.StockShip stockShip : fleets.stockShips(request.factionId())) {
            if (NpcEliteFleets.slotTakes(slot, stockShip.hullSpec(), hullCheck)) {
                fittingVariantsByHull.computeIfAbsent(stockShip.hullId(), hullId -> new ArrayList<>()).add(stockShip);
            } else if (slot.admits(NpcPlanHull.of(stockShip.hullSpec()))) {
                turnedAwayHullIds.add(stockShip.hullId());
            }
        }
        JSONObject examples = new JSONObject().put("fittingHulls", fittingVariantsByHull.size()).put("turnedAwayHulls", turnedAwayHullIds.size());
        if (fittingVariantsByHull.isEmpty()) {
            return examples.put("ships", new JSONArray());
        }
        Random random = Seeds.derived(request.seed(), slotId.hashCode());
        List<String> hullIds = new ArrayList<>(fittingVariantsByHull.keySet());
        Collections.shuffle(hullIds, random);
        List<NpcPaperFleets.RosterShip> rosterShips = new ArrayList<>();
        for (String hullId : hullIds.subList(0, Math.min(count, hullIds.size()))) {
            List<NpcPaperFleets.StockShip> variants = fittingVariantsByHull.get(hullId);
            NpcPaperFleets.StockShip picked = variants.get(random.nextInt(variants.size()));
            rosterShips.add(new NpcPaperFleets.RosterShip(picked.variantId(), true, plan.id(), slot.id()));
        }
        NpcPaperFleets.PipelineFleet built = fleets.pipeline(request.factionId(), request.seed(), eliteBuildFor(request, fleets.elitePlan(request.planId())),
                new NpcPaperFleets.Roster(rosterShips, request.fleetType(), request.memberIdPrefix(slotId)));
        JSONArray ships = new JSONArray();
        for (PaperShip ship : built.ships()) {
            NpcPaperFleets.ShipOrdnance ordnance = built.ordnanceByShip().get(ship.name());
            ships.put(shipJson(ship, ordnance, ordnance.plan().slot()));
        }
        return examples.put("ships", ships);
    }

    private static NpcBuildPlan plan(String planId) throws Exception {
        WormholeAnchorDefinitions.register(ProjectFiles.csvRows(WormholeAnchorDefinitions.DATA_PATH));
        NpcShipBuilds.register(ProjectFiles.csvRows(NpcShipBuilds.DATA_PATH));
        NpcBuildarounds.register(ProjectFiles.csvRows(NpcBuildarounds.DATA_PATH));
        NpcBuildPlans.register(ProjectFiles.csvRows(NpcBuildPlans.DATA_PATH));
        NpcBuildPlan plan = NpcBuildPlans.byId(planId);
        if (plan == null) {
            throw new IllegalArgumentException("npc_build_plans.csv has no plan " + planId);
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


    private JSONObject fleetJson(NpcPaperFleets.PipelineFleet fleet, NpcPlanReport.ThemeAsk ask, List<NpcSlotBuild> slotsOfOurs) throws JSONException {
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
            ships.put(shipJson(ship, ordnance, index < slotsOfOurs.size() ? slotsOfOurs.get(index) : null));
        }
        JSONObject dpByGroupJson = new JSONObject();
        for (Map.Entry<NpcWeaponFamily, Float> groupDp : dpByGroup.entrySet()) {
            dpByGroupJson.put(groupDp.getKey().tag(), rounded(groupDp.getValue()));
        }
        return new JSONObject().put("realised", finite(cohesion.realised())).put("concentration", finite(cohesion.concentration()))
                .put("concentratedGroup", cohesion.concentratedFamily() == null ? JSONObject.NULL : cohesion.concentratedFamily().tag())
                .put("dpByGroup", dpByGroupJson).put("ships", ships);
    }

    private JSONObject shipJson(PaperShip ship, NpcPaperFleets.ShipOrdnance ordnance, NpcSlotBuild slot) throws JSONException {
        ShipHullSpecAPI hullSpec = fleets.hullSpec(ship.hullId());
        NpcPlanFacts facts = ordnance.plan();
        NpcWeaponFamily dominant = facts.plan().dominant();
        JSONObject shipJson = new JSONObject()
                .put("name", ship.name())
                .put("hullId", ship.hullId())
                .put("hullName", names.hullName(ship.hullId()))
                .put("hullSize", hullSpec.getHullSize().name())
                .put("dp", rounded(facts.deploymentPoints()))
                .put("role", orNull(facts.roleId()))
                .put("job", orNull(facts.jobId()))
                .put("safetyOverrides", runsSafetyOverrides(ordnance))
                .put("convertedHangar", ordnance.hullMods().contains(HullMods.CONVERTED_HANGAR))
                .put("weapons", weaponsJson(facts.weapons()))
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
                .put("slotScore", slot == null ? 0d : rounded(NpcPlanSlotAssignment.score(slot.slot(), NpcPlanHull.of(hullSpec))))
                .put("matchesSlot", slot != null && dominant == slot.mainGroup());
        putModName(shipJson, modIdsByHull.get(ship.hullId()));
        if (facts.weapons().stream().anyMatch(weapon -> scriptedModWeapon(weapon.id()))) {
            shipJson.put("scriptedWeapons", true);
        }
        return shipJson;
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

    private static Object buildaroundJson(NpcSlotBuild slot, ShipHullSpecAPI hullSpec, NpcPlanFacts facts) throws JSONException {
        NpcBuildaround buildaround = slot == null ? null : slot.buildaround();
        if (buildaround == null) {
            return JSONObject.NULL;
        }
        Set<String> takenTypeIds = new HashSet<>();
        facts.nodes().forEach(node -> takenTypeIds.add(node.typeId()));
        JSONArray missingNodes = new JSONArray();
        for (String typeId : NpcBuildaroundFit.requiredTypeIds(buildaround, hullSpec)) {
            if (!takenTypeIds.contains(typeId)) {
                SkillType type = SkillTree.getType(typeId);
                missingNodes.put(new JSONObject().put("id", typeId).put("name", type == null ? typeId : type.getDisplayName()));
            }
        }
        JSONArray missingWings = new JSONArray();
        buildaround.wingIds().stream().filter(wingId -> !facts.wingIds().contains(wingId)).forEach(missingWings::put);
        List<WeaponSpecAPI> fitted = facts.weapons().stream().map(weapon -> GameSpecs.weaponOrNull(weapon.id())).filter(Objects::nonNull).toList();
        JSONArray weaponRules = new JSONArray();
        boolean rulesMet = true;
        for (NpcWeaponRule rule : buildaround.weaponRules().rules()) {
            boolean ruleMet = rule.metBy(fitted);
            rulesMet &= ruleMet;
            weaponRules.put(new JSONObject().put("rule", rule.text()).put("share", rounded(rule.shareIn(fitted))).put("met", ruleMet));
        }
        boolean met = missingNodes.length() == 0 && missingWings.length() == 0 && rulesMet;
        return new JSONObject().put("id", buildaround.id()).put("met", met).put("missingNodes", missingNodes).put("missingWings", missingWings)
                .put("weaponRules", weaponRules);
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
