package exiledsector.effects;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.ProjectFiles;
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
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.plan.NpcBuildPlan;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcPlanHull;
import exiledsector.skills.npc.plan.NpcPlanSlot;
import exiledsector.skills.npc.plan.NpcPlanSlotAssignment;
import exiledsector.skills.npc.theme.NpcFleetTheme;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

public final class NpcSampleFleets implements AutoCloseable {

    public record Request(String planId, String factionId, String fleetType, int fleetPoints, NpcBuildQuality quality, Integer level, long seed) {

        String memberIdPrefix(String part) {
            return String.join("_", planId, factionId, String.valueOf(fleetType), String.valueOf(fleetPoints), quality.name(), String.valueOf(level),
                    String.valueOf(seed), part);
        }
    }

    private static final double ROUNDING = 1000d;
    private static final float ELITE_SKILL_LEVEL = 2f;

    private final NpcPaperFleets fleets;
    private final VanillaNames names;
    private final NpcShipPictures pictures;

    private NpcSampleFleets(NpcPaperFleets fleets, VanillaCombatData combatData) throws Exception {
        this.fleets = fleets;
        this.names = VanillaNames.load(combatData);
        this.pictures = new NpcShipPictures(combatData);
    }

    public static boolean available() {
        return NpcPaperFleets.available();
    }

    public static NpcSampleFleets open() throws Exception {
        NpcPaperFleets fleets = NpcPaperFleets.open();
        try {
            fleets.registerAllStockVariants();
            return new NpcSampleFleets(fleets, VanillaCombatData.load());
        } catch (Exception | Error e) {
            fleets.close();
            throw e;
        }
    }

    public JSONObject fleet(Request request) throws Exception {
        NpcBuildPlan plan = plan(request.planId());
        NpcFleetTheme theme = fleets.theme(request.planId());
        NpcPaperFleets.Build build = buildFor(request, theme);
        NpcPaperFleets.Roster roster = fleets.rosterOf(request.factionId(), request.seed(), request.fleetPoints(), request.fleetType());
        if (roster.ships().isEmpty()) {
            throw new IllegalArgumentException("The paper fleets know no " + request.factionId() + " stock variants");
        }
        NpcPaperFleets.PipelineFleet ours = fleets.pipeline(request.factionId(), request.seed(), build, withMemberIds(roster, request.memberIdPrefix("ours")));
        NpcPaperFleets.PipelineFleet twin = fleets.pipeline(request.factionId(), request.seed(), build.refitOnly(),
                withMemberIds(roster, request.memberIdPrefix("twin")));
        NpcPlanReport.ThemeAsk ask = theme == null ? null : NpcPlanReport.ThemeAsk.of(theme);
        return new JSONObject().put("themeId", ours.themeId() == null ? JSONObject.NULL : ours.themeId())
                .put("ours", fleetJson(ours, plan, ask, request.seed())).put("twin", fleetJson(twin, plan, ask, request.seed()));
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
        for (NpcPaperFleets.StockShip stockShip : fleets.stockShips(request.factionId())) {
            if (slot.admits(NpcPlanHull.of(stockShip.hullSpec()))) {
                fittingVariantsByHull.computeIfAbsent(stockShip.hullId(), hullId -> new ArrayList<>()).add(stockShip);
            }
        }
        JSONObject examples = new JSONObject().put("fittingHulls", fittingVariantsByHull.size());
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
            boolean safetyOverrides = random.nextFloat() < slot.safetyOverridesChance() && canRunSafetyOverrides(picked.hullSpec());
            rosterShips.add(new NpcPaperFleets.RosterShip(picked.variantId(), true, slot.roleId(), slot.jobId(), safetyOverrides));
        }
        NpcPaperFleets.PipelineFleet built = fleets.pipeline(request.factionId(), request.seed(), buildFor(request, fleets.theme(request.planId())),
                new NpcPaperFleets.Roster(rosterShips, request.fleetType(), request.memberIdPrefix(slotId)));
        JSONArray ships = new JSONArray();
        for (PaperShip ship : built.ships()) {
            NpcPlanHull hull = NpcPlanHull.of(fleets.hullSpec(ship.hullId()));
            ships.put(shipJson(ship, built.ordnanceByShip().get(ship.name()), slot, NpcPlanSlotAssignment.score(slot, hull)));
        }
        return examples.put("ships", ships);
    }

    private static NpcBuildPlan plan(String planId) throws Exception {
        NpcBuildPlans.register(ProjectFiles.csvRows(NpcBuildPlans.DATA_PATH));
        NpcBuildPlan plan = NpcBuildPlans.byId(planId);
        if (plan == null) {
            throw new IllegalArgumentException("npc_build_plans.csv has no plan " + planId);
        }
        return plan;
    }

    private static NpcPaperFleets.Build buildFor(Request request, NpcFleetTheme theme) {
        NpcPaperFleets.Build build = NpcPaperFleets.Build.of(request.quality());
        if (request.level() != null) {
            build = build.withNodes(request.level());
        }
        return theme == null ? build : build.withTheme(theme.id());
    }

    private static boolean canRunSafetyOverrides(ShipHullSpecAPI hullSpec) {
        return hullSpec.getHullSize() != HullSize.CAPITAL_SHIP && hullSpec.getFighterBays() <= 0;
    }

    private JSONObject fleetJson(NpcPaperFleets.PipelineFleet fleet, NpcBuildPlan plan, NpcPlanReport.ThemeAsk ask, long seed) throws JSONException {
        NpcPlanReport.FleetCohesion cohesion = NpcPlanReport.FleetCohesion.of(fleet, ask);
        Map<String, NpcPlanSlotAssignment.Placement> placements = placementsOf(fleet, plan, seed);
        Map<NpcWeaponFamily, Float> dpByGroup = new EnumMap<>(NpcWeaponFamily.class);
        JSONArray ships = new JSONArray();
        for (PaperShip ship : fleet.ships()) {
            NpcPaperFleets.ShipOrdnance ordnance = fleet.ordnanceByShip().get(ship.name());
            NpcWeaponFamily dominant = ordnance.plan().plan().dominant();
            if (dominant != null) {
                dpByGroup.merge(dominant, ordnance.plan().deploymentPoints(), Float::sum);
            }
            NpcPlanSlotAssignment.Placement placement = placements.get(ship.name());
            ships.put(shipJson(ship, ordnance, plan.slot(placement.slotId()), placement.score()));
        }
        JSONObject dpByGroupJson = new JSONObject();
        for (Map.Entry<NpcWeaponFamily, Float> groupDp : dpByGroup.entrySet()) {
            dpByGroupJson.put(groupDp.getKey().tag(), rounded(groupDp.getValue()));
        }
        return new JSONObject().put("realised", finite(cohesion.realised())).put("concentration", finite(cohesion.concentration()))
                .put("concentratedGroup", cohesion.concentratedFamily() == null ? JSONObject.NULL : cohesion.concentratedFamily().tag())
                .put("dpByGroup", dpByGroupJson).put("ships", ships);
    }

    private Map<String, NpcPlanSlotAssignment.Placement> placementsOf(NpcPaperFleets.PipelineFleet fleet, NpcBuildPlan plan, long seed) {
        List<NpcPlanSlotAssignment.Ship> ships = new ArrayList<>();
        for (PaperShip ship : fleet.ships()) {
            ships.add(new NpcPlanSlotAssignment.Ship(ship.name(), NpcPlanHull.of(fleets.hullSpec(ship.hullId())), ship.deploymentPoints()));
        }
        Map<String, NpcPlanSlotAssignment.Placement> placements = new HashMap<>();
        NpcPlanSlotAssignment.assign(plan, ships, seed).forEach(placement -> placements.put(placement.shipId(), placement));
        return placements;
    }

    private JSONObject shipJson(PaperShip ship, NpcPaperFleets.ShipOrdnance ordnance, NpcPlanSlot slot, float slotScore) throws JSONException {
        NpcPlanFacts facts = ordnance.plan();
        NpcWeaponFamily dominant = facts.plan().dominant();
        return new JSONObject()
                .put("name", ship.name())
                .put("hullId", ship.hullId())
                .put("hullName", names.hullName(ship.hullId()))
                .put("hullSize", fleets.hullSpec(ship.hullId()).getHullSize().name())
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
                .put("slot", slot.id())
                .put("slotScore", rounded(slotScore))
                .put("matchesSlot", dominant == slot.mainGroup());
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
            weaponsJson.put(new JSONObject().put("id", weapon.id()).put("name", names.weaponName(weapon.id())).put("range", Math.round(weapon.range()))
                    .put("group", NpcOffence.familyOf(weapon).tag()).put("pointDefense", !NpcOffence.counts(weapon)));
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
