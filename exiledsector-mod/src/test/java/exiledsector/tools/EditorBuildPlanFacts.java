package exiledsector.tools;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.data.CsvRows;
import exiledsector.data.EnumKeys;
import exiledsector.skills.npc.combat.VanillaCombatData;
import exiledsector.skills.npc.combat.VanillaCombatData.HullRow;
import exiledsector.skills.npc.combat.VanillaCombatData.WeaponRow;
import exiledsector.skills.npc.combat.VanillaCombatData.WingRow;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.VanillaShipData;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.officer.NpcOfficerSkills;
import exiledsector.skills.npc.plan.NpcPlanHull;
import exiledsector.skills.npc.plan.NpcPlanHulls;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

final class EditorBuildPlanFacts {

    static final String REQUEST_KEY = "buildPlanFacts";
    private static final String SKILL_DATA_PATH = "characters/skills/skill_data.csv";
    private static final Set<String> NOT_FLEET_SHIP_HINTS = Set.of("CIVILIAN", "STATION");
    private static final Set<String> POINT_DEFENSE_HINTS = Set.of("PD", "PD_ONLY");
    private static final Set<HullSize> SHIP_SIZES = EnumSet.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER, HullSize.CAPITAL_SHIP);
    private static final double SHARE_ROUNDING = 100d;
    private static final Comparator<SlotKind> SLOT_KIND_ORDER = Comparator.comparing(SlotKind::type)
            .thenComparing(SlotKind::size, Comparator.reverseOrder());

    private record HullFacts(String name, HullRow hullRow, ShipHullSpecAPI hullSpec, NpcPlanHull planHull) {
    }

    private record GameFacts(VanillaCombatData combatData, Map<String, HullFacts> hullsById, Map<String, String> weaponNames,
                             Map<String, String> hullNames, Map<String, Set<String>> knownHullIds, Map<String, Set<String>> knownWeaponIds,
                             Map<String, Set<String>> knownWingIds, Map<String, String> factionNames, Map<String, String> officerSkillNames) {

        Set<String> knownTo(Map<String, Set<String>> knownIdsByFaction, Collection<String> factionIds) {
            Set<String> known = new TreeSet<>();
            factionIds.forEach(factionId -> known.addAll(knownIdsByFaction.getOrDefault(factionId, Set.of())));
            return known;
        }

        NpcWeaponFamily groupOf(String weaponId) {
            WeaponRow weapon = combatData.weapon(weaponId);
            if (weapon == null) {
                return null;
            }
            return NpcWeaponFamily.of(EnumKeys.parse(WeaponType.class, weapon.weaponType()), weapon.beam(), weapon.missile(),
                    EnumKeys.parse(DamageType.class, weapon.damageType()));
        }
    }

    private record SlotKind(WeaponType type, WeaponSize size) {
    }

    private record ListedIds(Set<String> hullIds, Set<String> weaponIds, Set<String> wingIds) {
    }

    private GameFacts loadedFacts;

    JSONObject respond(JSONObject request) throws JSONException {
        if (!VanillaWeaponData.available()) {
            return new JSONObject().put("error", "The hull and weapon checks need the vanilla game data in " + VanillaWeaponData.GAME_DATA_FOLDER);
        }
        GameFacts gameFacts = gameFacts();
        ListedIds listedIds = new ListedIds(new TreeSet<>(), new TreeSet<>(), new TreeSet<>());
        JSONObject plans = new JSONObject();
        JSONArray requestedPlans = request.optJSONArray("plans");
        for (int planIndex = 0; requestedPlans != null && planIndex < requestedPlans.length(); planIndex++) {
            JSONObject plan = requestedPlans.getJSONObject(planIndex);
            plans.put(plan.optString("id"), planJson(gameFacts, plan, listedIds));
        }
        JSONObject hulls = new JSONObject();
        for (String hullId : listedIds.hullIds()) {
            HullFacts hull = gameFacts.hullsById().get(hullId);
            listedIds.weaponIds().addAll(hull.hullRow().builtInWeapons().values());
            listedIds.wingIds().addAll(hull.hullRow().builtInWings());
            hulls.put(hullId, hullJson(hull));
        }
        return new JSONObject().put("factions", new JSONArray(gameFacts.knownHullIds().keySet())).put("hulls", hulls)
                .put("weapons", weaponsJson(gameFacts, listedIds.weaponIds())).put("wings", wingsJson(gameFacts, listedIds.wingIds())).put("plans", plans)
                .put("factionNames", new JSONObject(gameFacts.factionNames())).put("skillNames", new JSONObject(gameFacts.officerSkillNames()));
    }

    private static JSONObject planJson(GameFacts gameFacts, JSONObject plan, ListedIds listedIds) throws JSONException {
        List<String> factionIds = VanillaWeaponData.strings(plan.optJSONArray("factions"));
        Set<String> knownHullIds = gameFacts.knownTo(gameFacts.knownHullIds(), factionIds);
        knownHullIds.retainAll(gameFacts.hullsById().keySet());
        Set<String> knownWeaponIds = gameFacts.knownTo(gameFacts.knownWeaponIds(), factionIds);
        Set<String> knownWingIds = gameFacts.knownTo(gameFacts.knownWingIds(), factionIds);
        listedIds.hullIds().addAll(knownHullIds);
        JSONObject slots = new JSONObject();
        JSONArray requestedSlots = plan.optJSONArray("slots");
        for (int slotIndex = 0; requestedSlots != null && slotIndex < requestedSlots.length(); slotIndex++) {
            JSONObject slot = requestedSlots.getJSONObject(slotIndex);
            NpcWeaponFamily mainGroup = NpcWeaponFamily.byTag(slot.optString("main"));
            NpcPlanHulls slotHulls = NpcPlanHulls.parse(CsvRows.entries(slot.optString("hulls")), new ArrayList<>());
            List<String> qualifyingHullIds = mainGroup == null ? List.of()
                    : knownHullIds.stream().filter(hullId -> slotHulls.admits(gameFacts.hullsById().get(hullId).planHull(), mainGroup)).toList();
            JSONObject idsByGroup = new JSONObject();
            for (NpcWeaponFamily group : slotGroups(mainGroup, slot.optString("complement"))) {
                boolean wings = group == NpcWeaponFamily.STRIKECRAFT;
                List<String> groupIds = wings ? List.copyOf(knownWingIds)
                        : knownWeaponIds.stream().filter(weaponId -> gameFacts.groupOf(weaponId) == group).toList();
                (wings ? listedIds.wingIds() : listedIds.weaponIds()).addAll(groupIds);
                idsByGroup.put(group.tag(), new JSONArray(groupIds));
            }
            slots.put(slot.optString("id"), new JSONObject().put("hulls", new JSONArray(qualifyingHullIds)).put("groups", idsByGroup));
        }
        return new JSONObject().put("knownHulls", new JSONArray(knownHullIds)).put("slots", slots);
    }

    private static JSONObject weaponsJson(GameFacts gameFacts, Set<String> weaponIds) throws JSONException {
        JSONObject weapons = new JSONObject();
        for (String weaponId : weaponIds) {
            WeaponRow weapon = gameFacts.combatData().weapon(weaponId);
            if (weapon != null) {
                weapons.put(weaponId, weaponJson(weapon, gameFacts.weaponNames().getOrDefault(weaponId, weaponId), gameFacts.groupOf(weaponId)));
            }
        }
        return weapons;
    }

    private static JSONObject wingsJson(GameFacts gameFacts, Set<String> wingIds) throws JSONException {
        JSONObject wings = new JSONObject();
        for (String wingId : wingIds) {
            WingRow wing = gameFacts.combatData().wing(wingId);
            if (wing != null) {
                String fighterHullId = gameFacts.combatData().variantHull(wing.variantId());
                wings.put(wingId, new JSONObject().put("name", gameFacts.hullNames().getOrDefault(fighterHullId, wingId)).put("role", wing.role())
                        .put("range", Math.round(wing.range())));
            }
        }
        return wings;
    }

    private static Set<NpcWeaponFamily> slotGroups(NpcWeaponFamily mainGroup, String complementText) {
        Set<NpcWeaponFamily> groups = new LinkedHashSet<>();
        if (mainGroup != null) {
            groups.add(mainGroup);
        }
        for (String groupId : CsvRows.entries(complementText)) {
            NpcWeaponFamily group = NpcWeaponFamily.byTag(groupId);
            if (group != null) {
                groups.add(group);
            }
        }
        return groups;
    }

    private static JSONObject hullJson(HullFacts hull) throws JSONException {
        Map<SlotKind, Integer> slotCounts = new TreeMap<>(SLOT_KIND_ORDER);
        for (WeaponSlotAPI slot : hull.hullSpec().getAllWeaponSlotsCopy()) {
            if (!slot.isBuiltIn() && slot.getWeaponType() != WeaponType.BUILT_IN) {
                slotCounts.merge(new SlotKind(slot.getWeaponType(), slot.getSlotSize()), 1, Integer::sum);
            }
        }
        JSONArray slots = new JSONArray();
        for (Map.Entry<SlotKind, Integer> slotCount : slotCounts.entrySet()) {
            slots.put(new JSONObject().put("type", slotCount.getKey().type().name()).put("size", slotCount.getKey().size().name())
                    .put("count", slotCount.getValue()));
        }
        JSONObject groupShares = new JSONObject();
        for (NpcWeaponFamily group : NpcWeaponFamily.values()) {
            groupShares.put(group.tag(), Math.round(hull.planHull().mountShare(group) * SHARE_ROUNDING) / SHARE_ROUNDING);
        }
        HullRow hullRow = hull.hullRow();
        return new JSONObject()
                .put("name", hull.name())
                .put("size", hull.planHull().hullSize().name())
                .put("bays", hullRow.fighterBays())
                .put("shield", hullRow.shieldType())
                .put("phase", hull.planHull().phase())
                .put("slots", slots)
                .put("builtInWeapons", new JSONArray(new LinkedHashSet<>(hullRow.builtInWeapons().values())))
                .put("builtInWings", new JSONArray(new LinkedHashSet<>(hullRow.builtInWings())))
                .put("groupShares", groupShares);
    }

    private static JSONObject weaponJson(WeaponRow weapon, String name, NpcWeaponFamily group) throws JSONException {
        return new JSONObject()
                .put("name", name)
                .put("group", group == null ? JSONObject.NULL : group.tag())
                .put("type", weapon.weaponType())
                .put("size", weapon.size())
                .put("range", Math.round(weapon.range()))
                .put("damageType", weapon.damageType())
                .put("pointDefense", weapon.hints().stream().anyMatch(POINT_DEFENSE_HINTS::contains));
    }

    private GameFacts gameFacts() {
        if (loadedFacts == null) {
            try {
                loadedFacts = loadGameFacts();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            } catch (JSONException e) {
                throw new IllegalStateException("Could not read the vanilla game data: " + e.getMessage(), e);
            }
        }
        return loadedFacts;
    }

    private static GameFacts loadGameFacts() throws IOException, JSONException {
        VanillaCombatData combatData = VanillaCombatData.load();
        VanillaShipData shipData = VanillaShipData.load();
        GameContent content = GameContent.current();
        Map<String, String> hullNames = new HashMap<>();
        Set<String> notFleetShipIds = new TreeSet<>();
        for (Map<String, String> row : content.csvRows(VanillaShipData.SHIP_DATA_PATH)) {
            String hullId = row.getOrDefault("id", "").trim();
            hullNames.put(hullId, row.getOrDefault("name", hullId).trim());
            if (VanillaWeaponData.listEntries(row.getOrDefault("hints", "")).stream().anyMatch(NOT_FLEET_SHIP_HINTS::contains)) {
                notFleetShipIds.add(hullId);
            }
        }
        for (Path skinFile : content.files(VanillaShipData.SKINS_PATH, ".skin", true)) {
            JSONObject skin = content.json(skinFile);
            if (skin != null) {
                String baseHullId = skin.optString("baseHullId");
                String skinHullId = skin.optString("skinHullId");
                hullNames.putIfAbsent(skinHullId, skin.optString("hullName", hullNames.getOrDefault(baseHullId, skinHullId)));
                if (notFleetShipIds.contains(baseHullId)) {
                    notFleetShipIds.add(skinHullId);
                }
            }
        }
        Map<String, HullFacts> hullsById = new LinkedHashMap<>();
        shipData.hullsById().forEach((hullId, hull) -> {
            HullRow hullRow = combatData.hull(hullId);
            HullSize hullSize = hullRow == null ? null : EnumKeys.parse(HullSize.class, hullRow.size());
            if (hullSize != null && SHIP_SIZES.contains(hullSize) && !notFleetShipIds.contains(hullId)) {
                NpcHullFrame hullFrame = new NpcHullFrame(false, false, hullRow.fighterBays(), false, NpcHullFrame.slotWeightsOf(hull.spec()));
                hullsById.put(hullId, new HullFacts(hullNames.getOrDefault(hullId, hullId), hullRow, hull.spec(),
                        new NpcPlanHull(hullSize, hullRow.shielded(), hullRow.phase(), hullFrame)));
            }
        });
        Map<String, String> weaponNames = new HashMap<>();
        for (Map<String, String> row : content.csvRows(VanillaWeaponData.WEAPON_DATA_PATH)) {
            weaponNames.put(row.getOrDefault("id", "").trim(), row.getOrDefault("name", "").trim());
        }
        Map<String, String> factionNames = new TreeMap<>();
        for (JSONObject faction : content.factions()) {
            String factionId = faction.optString("id");
            factionNames.put(factionId, faction.optString("displayName", factionId));
        }
        Map<String, String> officerSkillNames = new TreeMap<>();
        for (Map<String, String> row : content.csvRows(SKILL_DATA_PATH)) {
            String skillId = row.getOrDefault("id", "").trim();
            if (NpcOfficerSkills.MANAGED_SKILL_IDS.contains(skillId)) {
                officerSkillNames.put(skillId, row.getOrDefault("name", skillId).trim());
            }
        }
        return new GameFacts(combatData, hullsById, weaponNames, hullNames, shipData.knownHullIdsByFaction(), combatData.knownWeaponIdsByFaction(),
                combatData.knownWingIdsByFaction(), factionNames, officerSkillNames);
    }
}
