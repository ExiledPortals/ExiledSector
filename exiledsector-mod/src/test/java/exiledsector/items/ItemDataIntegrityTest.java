package exiledsector.items;

import exiledsector.items.ItemDataIntegrity.Severity;
import exiledsector.items.ItemDataIntegrity.Violation;
import exiledsector.items.hull.HullItem;
import exiledsector.items.modifier.CorruptionTier;
import exiledsector.items.modifier.ItemImplicits;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.PrototypeImplicits;
import exiledsector.items.starchart.StarChartDefinitions;
import exiledsector.items.starchart.StarChartImplicits;
import exiledsector.items.starchart.StarChartItems;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineImplicits;
import exiledsector.items.subroutine.UniqueSubroutineRadii;
import exiledsector.skills.tags.ThemeTags;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemDataIntegrityTest {

    private static JSONObject modifier(String id, String slot, String lines, String name) throws JSONException {
        return HullItemRows.modifierRow(id, slot, lines, name);
    }

    private static JSONObject subroutine(String id, String subroutineKind) throws JSONException {
        return ItemFixtures.subroutineRow(id).put(SubroutineDefinitions.SUBROUTINE_KIND_COLUMN, subroutineKind);
    }

    private static JSONObject poolItem(String id, String prefixes, String suffixes, boolean unique) throws JSONException {
        return HullItemRows.row(id, "bridge", prefixes, suffixes).put("unique", unique ? "TRUE" : "");
    }

    private static JSONObject hullItem(String id, String section, String prefixes, String suffixes) throws JSONException {
        return HullItemRows.row(id, section, prefixes, suffixes);
    }

    private static JSONObject implicit(String section, String implicits) throws JSONException {
        return new JSONObject().put("section", section).put("implicits", implicits);
    }

    private static List<Violation> check(JSONArray modifiers, JSONArray subroutines, JSONArray hullItems, JSONArray implicits) throws JSONException {
        return ItemDataChecks.check(modifiers, subroutines, hullItems, implicits);
    }

    private static List<String> errors(JSONArray modifiers, JSONArray subroutines, JSONArray hullItems, JSONArray implicits) throws JSONException {
        return check(modifiers, subroutines, hullItems, implicits).stream()
                .filter(violation -> violation.severity() == Severity.ERROR).map(Violation::message).toList();
    }

    private static List<String> errors(JSONArray modifiers, JSONArray subroutines, JSONArray implicits) throws JSONException {
        return errors(modifiers, subroutines, validHullItems(), implicits);
    }

    private static JSONArray validModifiers() throws JSONException {
        return new JSONArray()
                .put(modifier("HULL_MULT", "prefix", "HULL_MULT:4:6", "Reinforced"))
                .put(modifier("ARMOR_PERCENT", "suffix", "ARMOR_PERCENT:6:9", "Plating"))
                .put(modifier("HYBRID_ARMOR_HULL", "implicit", "ARMOR_PERCENT:5:10; HULL_PERCENT:3:6", ""));
    }

    private static JSONArray validSubroutines() throws JSONException {
        return new JSONArray().put(subroutine("chip", "MODSPEC_CACHE"));
    }

    private static JSONArray validHullItems() throws JSONException {
        return new JSONArray().put(hullItem("plate", "armor_plating", "@HULL_MULT:10", "@ARMOR_PERCENT"));
    }

    private static JSONArray validImplicits() throws JSONException {
        return new JSONArray().put(implicit("armor_plating", "@HYBRID_ARMOR_HULL"));
    }

    @Test
    void theShippedItemDataHasNoIntegrityErrors() throws Exception {
        List<Violation> violations = check(HullItemRows.shippedRows(ItemModifiers.dataPath()), HullItemRows.shippedRows(SubroutineDefinitions.dataPath()),
                HullItemRows.shippedRows(HullItem.definitionsPath()), HullItemRows.shippedRows(ItemImplicits.dataPath()));

        assertEquals(List.of(), violations.stream().filter(violation -> violation.severity() == Severity.ERROR).toList());
    }

    @Test
    void theShippedSubroutineCorruptionPoolIsCheckedAndCountsAsUsed() throws Exception {
        List<Violation> violations = ItemDataChecks.checkAll(HullItemRows.shippedRows(ItemModifiers.dataPath()),
                HullItemRows.shippedRows(SubroutineDefinitions.dataPath()), HullItemRows.shippedRows(HullItem.definitionsPath()),
                HullItemRows.shippedRows(ItemImplicits.dataPath()), new JSONArray(), new JSONArray(), new JSONArray(),
                HullItemRows.shippedRows(SubroutineImplicits.DATA_PATH), new JSONArray());

        assertEquals(List.of(), violations.stream().filter(violation -> violation.severity() == Severity.ERROR).toList());
        assertTrue(violations.stream().noneMatch(violation -> violation.message().contains("_SUBROUTINE_IMPLICIT")), violations.toString());
    }

    @Test
    void theShippedHullItemCorruptionPoolIsCheckedAndCountsAsUsed() throws Exception {
        List<Violation> violations = ItemDataChecks.checkAll(HullItemRows.shippedRows(ItemModifiers.dataPath()),
                HullItemRows.shippedRows(SubroutineDefinitions.dataPath()), HullItemRows.shippedRows(HullItem.definitionsPath()),
                HullItemRows.shippedRows(ItemImplicits.dataPath()), new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(),
                HullItemRows.shippedRows(ItemImplicits.corruptionDataPath()));

        assertEquals(List.of(), violations.stream().filter(violation -> violation.severity() == Severity.ERROR).toList());
        assertTrue(violations.stream().noneMatch(violation -> violation.message().contains("_CORRUPTION_IMPLICIT")), violations.toString());
    }

    @Test
    void theSubroutineCorruptionPoolOnlyTakesSubroutineImplicits() throws Exception {
        JSONArray pool = new JSONArray().put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@HYBRID_ARMOR_HULL"));

        List<String> errors = ItemDataChecks.checkAll(validModifiers(), validSubroutines(), validHullItems(), validImplicits(),
                new JSONArray(), new JSONArray(), new JSONArray(), pool, new JSONArray()).stream()
                .filter(violation -> violation.severity() == Severity.ERROR).map(Violation::message).toList();

        assertEquals(1, errors.size(), errors.toString());
        assertTrue(errors.get(0).contains("HYBRID_ARMOR_HULL"), errors.toString());
    }

    @Test
    void theHullItemCorruptionPoolOnlyTakesHullItemImplicits() throws Exception {
        JSONArray pool = new JSONArray().put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@ARMOR_PERCENT"));

        List<String> errors = ItemDataChecks.checkAll(validModifiers(), validSubroutines(), validHullItems(), validImplicits(),
                new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(), pool).stream()
                .filter(violation -> violation.severity() == Severity.ERROR).map(Violation::message).toList();

        assertEquals(1, errors.size(), errors.toString());
        assertTrue(errors.get(0).contains("ARMOR_PERCENT") && errors.get(0).contains("hull item corruption pool"), errors.toString());
    }

    @Test
    void aCorruptionTierOverrideMustShareItsBaseEffectsAndAGeneratedIdMustBeFree() throws Exception {
        JSONArray modifiers = validModifiers()
                .put(HullItemRows.modifierRow("CARGO_CAPACITY_PERCENT_CORRUPTION", "implicit", "hull_item", "CARGO_CAPACITY_PERCENT:5:5", ""))
                .put(HullItemRows.modifierRow("CARGO_CAPACITY_PERCENT_CORRUPTION_TIER_2", "implicit", "hull_item", "CARGO_CAPACITY_PERCENT:8:8", ""))
                .put(HullItemRows.modifierRow("FLUX_CAPACITY_PERCENT_CORRUPTION", "implicit", "hull_item", "FLUX_CAPACITY_PERCENT:9:9", ""))
                .put(HullItemRows.modifierRow("FUEL_CAPACITY_PERCENT_CORRUPTION", "implicit", "hull_item", "FUEL_CAPACITY_PERCENT:5:5", ""))
                .put(HullItemRows.modifierRow("FUEL_CAPACITY_PERCENT_CORRUPTION_BIG", "implicit", "hull_item", "FUEL_CAPACITY_PERCENT:12:12", ""));
        JSONArray pool = new JSONArray()
                .put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@CARGO_CAPACITY_PERCENT_CORRUPTION").put(CorruptionTier.THIRD.overrideColumn(), "@FLUX_CAPACITY_PERCENT_CORRUPTION"))
                .put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@FUEL_CAPACITY_PERCENT_CORRUPTION").put(CorruptionTier.THIRD.overrideColumn(), "@FUEL_CAPACITY_PERCENT_CORRUPTION_BIG"));

        List<String> errors = ItemDataChecks.checkAll(modifiers, validSubroutines(), validHullItems(), validImplicits(),
                new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(), pool).stream()
                .filter(violation -> violation.severity() == Severity.ERROR).map(Violation::message).toList();

        assertEquals(List.of("the hull item corruption pool generates CARGO_CAPACITY_PERCENT_CORRUPTION_TIER_2 for tier 2 of CARGO_CAPACITY_PERCENT_CORRUPTION, but a modifier row already has that id; "
                        + "rename that row or list it in the tier_2 column",
                "the hull item corruption pool uses FLUX_CAPACITY_PERCENT_CORRUPTION for tier 3 of CARGO_CAPACITY_PERCENT_CORRUPTION, but it lacks some of "
                        + "CARGO_CAPACITY_PERCENT_CORRUPTION's effects"), errors);
    }

    @Test
    void aCorruptionTierOverrideMayAddLinesToItsBaseEffects() throws Exception {
        JSONArray modifiers = validModifiers()
                .put(HullItemRows.modifierRow("SYSTEM_COOLDOWN_PERCENT_CORRUPTION", "implicit", "hull_item", "SYSTEM_COOLDOWN_PERCENT:-10:-10", ""))
                .put(HullItemRows.modifierRow("HYBRID_SYSTEM_COOLDOWN_SYSTEM_CHARGES_CORRUPTION", "implicit", "hull_item",
                        "SYSTEM_COOLDOWN_PERCENT:-15:-15; SYSTEM_CHARGES_FLAT:1:1", ""));
        JSONArray pool = new JSONArray().put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@SYSTEM_COOLDOWN_PERCENT_CORRUPTION")
                .put(CorruptionTier.THIRD.overrideColumn(), "@HYBRID_SYSTEM_COOLDOWN_SYSTEM_CHARGES_CORRUPTION"));

        List<String> errors = ItemDataChecks.checkAll(modifiers, validSubroutines(), validHullItems(), validImplicits(),
                new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(), pool).stream()
                .filter(violation -> violation.severity() == Severity.ERROR).map(Violation::message).toList();

        assertEquals(List.of(), errors);
    }

    @Test
    void aRowStartingAboveTierOneTakesNoOverrideAtOrBelowItsFirstTier() throws Exception {
        JSONArray modifiers = validModifiers()
                .put(HullItemRows.modifierRow("AURA_EFFECT_PERCENT_CORRUPTION_TIER_2", "implicit", "hull_item", "AURA_EFFECT_PERCENT:5:5", ""))
                .put(HullItemRows.modifierRow("AURA_EFFECT_PERCENT_CORRUPTION_TIER_3", "implicit", "hull_item", "AURA_EFFECT_PERCENT:10:10", ""))
                .put(HullItemRows.modifierRow("CARGO_CAPACITY_PERCENT_CORRUPTION", "implicit", "hull_item", "CARGO_CAPACITY_PERCENT:5:5", ""))
                .put(HullItemRows.modifierRow("CARGO_CAPACITY_PERCENT_CORRUPTION_BIG", "implicit", "hull_item", "CARGO_CAPACITY_PERCENT:12:12", ""))
                .put(HullItemRows.modifierRow("FUEL_CAPACITY_PERCENT_CORRUPTION", "implicit", "hull_item", "FUEL_CAPACITY_PERCENT:5:5", ""));
        JSONArray pool = new JSONArray()
                .put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@AURA_EFFECT_PERCENT_CORRUPTION_TIER_2").put(CorruptionTier.FIRST_TIER_COLUMN, "2")
                        .put(CorruptionTier.THIRD.overrideColumn(), "@AURA_EFFECT_PERCENT_CORRUPTION_TIER_3"))
                .put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@CARGO_CAPACITY_PERCENT_CORRUPTION").put(CorruptionTier.FIRST_TIER_COLUMN, "3")
                        .put(CorruptionTier.THIRD.overrideColumn(), "@CARGO_CAPACITY_PERCENT_CORRUPTION_BIG"))
                .put(new JSONObject().put(SubroutineImplicits.IMPLICIT_COLUMN, "@FUEL_CAPACITY_PERCENT_CORRUPTION").put(CorruptionTier.FIRST_TIER_COLUMN, "4"));

        List<String> errors = ItemDataChecks.checkAll(modifiers, validSubroutines(), validHullItems(), validImplicits(),
                new JSONArray(), new JSONArray(), new JSONArray(), new JSONArray(), pool).stream()
                .filter(violation -> violation.severity() == Severity.ERROR).map(Violation::message).toList();

        assertEquals(List.of("the hull item corruption pool fills tier_3 for CARGO_CAPACITY_PERCENT_CORRUPTION, which starts at tier 3; leave it empty",
                "the hull item corruption pool lists \"4\" as the first tier of FUEL_CAPACITY_PERCENT_CORRUPTION; use 1, 2 or 3"), errors);
    }

    @Test
    void validDataPasses() throws Exception {
        assertEquals(List.of(), check(validModifiers(), validSubroutines(), validHullItems(), validImplicits()));
    }

    @Test
    void modifierIdsAreUniqueWellFormedAndFollowTheNamingConvention() throws Exception {
        JSONArray modifiers = validModifiers()
                .put(modifier("HULL_MULT", "prefix", "HULL_MULT:1:2", "Again"))
                .put(modifier("bad id", "prefix", "HULL_MULT:1:2", "Bad"))
                .put(modifier("STURDY", "prefix", "HULL_MULT:1:2", "Sturdy"))
                .put(modifier("ARMOR_AND_HULL", "prefix", "ARMOR_PERCENT:1:2; HULL_PERCENT:1:2", "Plated"));

        List<String> errors = errors(modifiers, validSubroutines(), validImplicits());

        assertTrue(errors.contains("id HULL_MULT is already used on line 2"), errors.toString());
        assertTrue(errors.contains("id \"bad id\" must be letters, digits and underscores"), errors.toString());
        assertTrue(errors.contains("STURDY has one effect, so its id must be HULL_MULT or HULL_MULT_<QUALIFIER>"), errors.toString());
        assertTrue(errors.contains("ARMOR_AND_HULL has several effects, so its id must start with HYBRID_"), errors.toString());
    }

    @Test
    void modifierLinesMustBeCurrentSkillEffectsWithoutWeights() throws Exception {
        JSONArray modifiers = validModifiers()
                .put(modifier("NOT_AN_EFFECT", "prefix", "NOT_AN_EFFECT:1:2", "Nope"))
                .put(modifier("HULL_PERCENT", "prefix", "HULL_PERCENT:1:2:50", "Weighted"))
                .put(modifier("ARMOR_FLAT", "implicit", "ARMOR_FLAT:1/2/3/4", ""))
                .put(modifier("TOP_SPEED_PERCENT", "sideways", "TOP_SPEED_PERCENT:1:2", "Swift"));

        List<String> errors = errors(modifiers, validSubroutines(), validImplicits());

        assertTrue(errors.contains("NOT_AN_EFFECT uses NOT_AN_EFFECT, which is not a skill effect"), errors.toString());
        assertTrue(errors.contains("HULL_PERCENT line \"HULL_PERCENT:1:2:50\" has a weight; weights belong on the pool entry"), errors.toString());
        assertTrue(errors.contains("ARMOR_FLAT is an implicit, so ARMOR_FLAT must roll a min:max range"), errors.toString());
        assertTrue(errors.contains("TOP_SPEED_PERCENT has slot \"sideways\"; expected implicit, prefix or suffix"), errors.toString());
    }

    @Test
    void everyModifierNamesTheItemTypesItRollsOn() throws Exception {
        JSONArray modifiers = validModifiers()
                .put(HullItemRows.modifierRow("HULL_PERCENT", "prefix", "", "HULL_PERCENT:1:2", "Sturdy"))
                .put(HullItemRows.modifierRow("TOP_SPEED_PERCENT", "prefix", "subroutine;star_map", "TOP_SPEED_PERCENT:1:2", "Swift"));

        List<String> errors = errors(modifiers, validSubroutines(), validImplicits());

        assertTrue(errors.contains("HULL_PERCENT needs at least one item type in item_types"), errors.toString());
        assertTrue(errors.contains("TOP_SPEED_PERCENT lists item type \"star_map\"; expected subroutine, unique_subroutine, doctrine, hull_item, star_chart, "
                        + "wormhole_anchor"), errors.toString());
    }

    @Test
    void subroutinesOnlyRollImplicitsAndAnItemOnlyRollsModifiersScopedToItsType() throws Exception {
        JSONArray modifiers = validModifiers()
                .put(HullItemRows.modifierRow("VENT_RATE_PERCENT", "prefix", "subroutine", "VENT_RATE_PERCENT:1:2", "Venting"))
                .put(HullItemRows.modifierRow("HULL_PERCENT_IMPLICIT", "implicit", "subroutine", "HULL_PERCENT:1:2", ""));
        JSONArray hullItems = validHullItems().put(hullItem("vent", "reactor", "@VENT_RATE_PERCENT", ""));
        JSONArray implicits = validImplicits().put(implicit("reactor", "@HULL_PERCENT_IMPLICIT"));

        List<String> errors = errors(modifiers, validSubroutines(), hullItems, implicits);

        assertEquals(List.of("VENT_RATE_PERCENT rolls on subroutine, but subroutines only roll corrupted implicits",
                "vent is a hull_item, but VENT_RATE_PERCENT only rolls on subroutine",
                "reactor is a hull_item, but HULL_PERCENT_IMPLICIT only rolls on subroutine"), errors);
    }

    @Test
    void subroutinesNeedAKnownKindAndListNoPrefixesOrSuffixes() throws Exception {
        JSONArray subroutines = validSubroutines()
                .put(subroutine("doctrine", " doctrine "))
                .put(subroutine("expansion", "EXPANSION"))
                .put(subroutine("kindless", ""))
                .put(subroutine("pooled", "MODSPEC_CACHE").put("prefixes", "@HULL_MULT").put("suffixes", "@ARMOR_PERCENT"));

        List<String> errors = errors(validModifiers(), subroutines, validImplicits());

        assertEquals(List.of("expansion has kind \"EXPANSION\"; expected one of MODSPEC_CACHE, DOCTRINE, BYPASS, UNIQUE, ROOT_CONDUIT",
                "kindless has kind \"\"; expected one of MODSPEC_CACHE, DOCTRINE, BYPASS, UNIQUE, ROOT_CONDUIT",
                "pooled lists prefixes or suffixes, but subroutines do not roll them"), errors);
    }

    private static JSONObject uniqueSubroutine(String id, String lines, String source) throws JSONException {
        return subroutine(id, "UNIQUE").put("unique", "true").put(SubroutineDefinitions.UNIQUE_LINES_COLUMN, lines)
                .put(SubroutineDefinitions.UNIQUE_SOURCE_COLUMN, source);
    }

    private static JSONArray modifiersWithUniqueLines() throws JSONException {
        return validModifiers()
                .put(HullItemRows.modifierRow("TOP_SPEED_PERCENT_RELIC", "prefix", "unique_subroutine", "TOP_SPEED_PERCENT:5:8", ""))
                .put(HullItemRows.modifierRow("VENT_RATE_PERCENT_RELIC", "suffix", "unique_subroutine", "VENT_RATE_PERCENT:5:8", ""));
    }

    @Test
    void aUniqueSubroutineListsItsLinesAndNamesASource() throws Exception {
        JSONArray subroutines = validSubroutines()
                .put(uniqueSubroutine("relic", "@TOP_SPEED_PERCENT_RELIC; HULL_PERCENT:3:3", "faction:pirates; site:station_research"));

        List<Violation> violations = check(modifiersWithUniqueLines(), subroutines, validHullItems(), validImplicits());

        assertEquals(List.of("VENT_RATE_PERCENT_RELIC rolls on unique_subroutine, so its slot must be prefix"),
                violations.stream().filter(violation -> violation.severity() == Severity.ERROR).map(Violation::message).toList());
    }

    @Test
    void uniqueSubroutineLinesAreCheckedAndOnlyUniqueSubroutinesHaveThem() throws Exception {
        JSONArray subroutines = validSubroutines()
                .put(subroutine("flagless", "UNIQUE").put(SubroutineDefinitions.UNIQUE_LINES_COLUMN, "@TOP_SPEED_PERCENT_RELIC")
                        .put(SubroutineDefinitions.UNIQUE_SOURCE_COLUMN, "faction:pirates"))
                .put(uniqueSubroutine("empty", "", "faction:pirates"))
                .put(uniqueSubroutine("sourceless", "@TOP_SPEED_PERCENT_RELIC", ""))
                .put(uniqueSubroutine("misplaced", "@TOP_SPEED_PERCENT_RELIC", "colony:jangala"))
                .put(uniqueSubroutine("weighted", "@TOP_SPEED_PERCENT_RELIC:5; HULL_PERCENT:1:2:3", "site:wreck"))
                .put(uniqueSubroutine("hull_only", "@HULL_MULT", "site:wreck"))
                .put(uniqueSubroutine("doubled", "@TOP_SPEED_PERCENT_RELIC; TOP_SPEED_PERCENT:1:1", "site:wreck"))
                .put(subroutine("volume_lines", "MODSPEC_CACHE").put(SubroutineDefinitions.UNIQUE_LINES_COLUMN, "HULL_PERCENT:1:2"));

        List<String> errors = errors(modifiersWithUniqueLines(), subroutines, validImplicits());

        assertTrue(errors.contains("flagless is a UNIQUE subroutine, so unique must be true"), errors.toString());
        assertTrue(errors.contains("empty is a UNIQUE subroutine but lists no lines"), errors.toString());
        assertTrue(errors.stream().noneMatch(error -> error.startsWith("sourceless")), errors.toString());
        assertTrue(errors.contains("misplaced: source \"colony:jangala\" is not faction:FACTION_ID or site:SALVAGE_SITE_ID"), errors.toString());
        assertTrue(errors.contains("weighted line \"@TOP_SPEED_PERCENT_RELIC:5\" has a weight or tier range, but every unique subroutine line always rolls"),
                errors.toString());
        assertTrue(errors.contains("weighted line \"HULL_PERCENT:1:2:3\" has a weight, but every unique subroutine line always rolls"), errors.toString());
        assertTrue(errors.contains("hull_only is a unique_subroutine, but HULL_MULT only rolls on hull_item"), errors.toString());
        assertTrue(errors.contains("doubled lists TOP_SPEED_PERCENT twice, as TOP_SPEED_PERCENT_RELIC and TOP_SPEED_PERCENT"), errors.toString());
        assertTrue(errors.contains("volume_lines lists lines, but only UNIQUE subroutines have them"), errors.toString());
    }

    @Test
    void aSocketLimitIsBlankOrAWholeNumberOfZeroOrMore() throws Exception {
        JSONArray subroutines = validSubroutines()
                .put(uniqueSubroutine("once", "@TOP_SPEED_PERCENT_RELIC", "site:wreck").put(SubroutineDefinitions.SOCKET_LIMIT_COLUMN, "1"))
                .put(uniqueSubroutine("unlimited", "@TOP_SPEED_PERCENT_RELIC", "site:wreck").put(SubroutineDefinitions.SOCKET_LIMIT_COLUMN, "0"))
                .put(uniqueSubroutine("negative", "@TOP_SPEED_PERCENT_RELIC", "site:wreck").put(SubroutineDefinitions.SOCKET_LIMIT_COLUMN, "-1"))
                .put(uniqueSubroutine("fractional", "@TOP_SPEED_PERCENT_RELIC", "site:wreck").put(SubroutineDefinitions.SOCKET_LIMIT_COLUMN, "1.5"));

        List<String> errors = errors(modifiersWithUniqueLines(), subroutines, validImplicits()).stream()
                .filter(error -> error.contains("socket limit")).toList();

        assertEquals(List.of("negative has socket limit \"-1\"; expected a whole number of 0 or more, or blank for no limit",
                "fractional has socket limit \"1.5\"; expected a whole number of 0 or more, or blank for no limit"), errors);
    }

    @Test
    void hullItemsNameARealSectionAndIdsAreUniqueAcrossBothFiles() throws Exception {
        JSONArray hullItems = validHullItems()
                .put(hullItem("drifting", "cargo_bay", "@HULL_MULT", ""))
                .put(hullItem("chip", "bridge", "@HULL_MULT", ""));

        List<String> errors = errors(validModifiers(), validSubroutines(), hullItems, validImplicits());

        assertEquals(List.of("drifting has section \"cargo_bay\", which is not a ship section",
                "id chip is already used in " + SubroutineDefinitions.dataPath()), errors);
    }

    @Test
    void onlyUniqueSubroutinesTakeARadiusAndItMustBeAKnownSize() throws Exception {
        JSONArray subroutines = validSubroutines()
                .put(uniqueSubroutine("ringed", "@TOP_SPEED_PERCENT_RELIC", "site:wreck").put(UniqueSubroutineRadii.RADIUS_COLUMN, "large"))
                .put(uniqueSubroutine("huge", "@TOP_SPEED_PERCENT_RELIC", "site:wreck").put(UniqueSubroutineRadii.RADIUS_COLUMN, "huge"))
                .put(subroutine("cache_ring", "MODSPEC_CACHE").put(UniqueSubroutineRadii.RADIUS_COLUMN, "extra_large"));

        List<String> errors = errors(modifiersWithUniqueLines(), subroutines, validImplicits());

        assertTrue(errors.contains("huge has radius \"huge\"; expected one of large, extra_large, or blank for none"), errors.toString());
        assertTrue(errors.contains("cache_ring has a radius, but only UNIQUE subroutines read it"), errors.toString());
        assertTrue(errors.stream().noneMatch(error -> error.startsWith("ringed")), errors.toString());
    }

    @Test
    void hullItemSourcesMustParseAndOnlyApplyToUniques() throws Exception {
        JSONArray hullItems = validHullItems()
                .put(poolItem("fleet_relic", "@HULL_MULT", "@ARMOR_PERCENT", true).put(HullItem.UNIQUE_SOURCE_COLUMN, "faction:pirates; site:wreck"))
                .put(poolItem("misplaced", "@HULL_MULT", "@ARMOR_PERCENT", true).put(HullItem.UNIQUE_SOURCE_COLUMN, "colony:jangala"))
                .put(poolItem("common", "@HULL_MULT", "@ARMOR_PERCENT", false).put(HullItem.UNIQUE_SOURCE_COLUMN, "faction:pirates"));

        List<Violation> violations = check(validModifiers(), validSubroutines(), hullItems, validImplicits());

        assertEquals(List.of("misplaced: source \"colony:jangala\" is not faction:FACTION_ID or site:SALVAGE_SITE_ID"),
                violations.stream().filter(violation -> violation.severity() == Severity.ERROR).map(Violation::message).toList());
        assertEquals(List.of("common names a source, but sources only apply to unique hull items"),
                violations.stream().filter(violation -> violation.severity() == Severity.WARNING).map(Violation::message).toList());
    }

    @Test
    void hullItemsAndSubroutinesMayOnlyNameAKnownVolume() throws Exception {
        ItemVolumes.bind(new TestAreas(Set.of("tania")));
        try {
            JSONArray hullItems = validHullItems()
                    .put(poolItem("tania_relic", "@HULL_MULT", "@ARMOR_PERCENT", true).put(ItemVolumes.VOLUME_COLUMN, "tania"))
                    .put(poolItem("lost_relic", "@HULL_MULT", "@ARMOR_PERCENT", true).put(ItemVolumes.VOLUME_COLUMN, "atlantis"));

            List<String> errors = errors(validModifiers(), validSubroutines(), hullItems, validImplicits());

            assertTrue(errors.contains("lost_relic names the volume \"atlantis\"; expected one of [tania]"), errors.toString());
            assertTrue(errors.stream().noneMatch(error -> error.startsWith("tania_relic")), errors.toString());
        } finally {
            ItemVolumes.bind(null);
        }
    }

    private record TestAreas(Set<String> volumes) implements ItemVolumes.Toggles {

        @Override
        public boolean modInstalled(String volume) {
            return true;
        }

        @Override
        public boolean switchedOn(String volume) {
            return true;
        }
    }

    @Test
    void poolEntriesMustReferenceExistingModifiersOfTheirSlot() throws Exception {
        JSONArray hullItems = validHullItems()
                .put(poolItem("inline", "HULL_MULT:4:6", "", false))
                .put(poolItem("missing", "@NO_SUCH_MODIFIER", "", false))
                .put(poolItem("wrong_side", "@ARMOR_PERCENT", "", false))
                .put(poolItem("twice", "@HULL_MULT; @HULL_MULT", "", false))
                .put(poolItem("heavy", "@HULL_MULT:0", "", false))
                .put(poolItem("plate", "@HULL_MULT", "", false));

        List<String> errors = errors(validModifiers(), validSubroutines(), hullItems, validImplicits());

        assertTrue(errors.contains("inline lists \"HULL_MULT:4:6\" inline; reference a modifier as @ID or @ID:weight"), errors.toString());
        assertTrue(errors.contains("missing references NO_SUCH_MODIFIER, which is not in " + ItemModifiers.dataPath()), errors.toString());
        assertTrue(errors.contains("wrong_side lists ARMOR_PERCENT in its prefix slot, but it is a suffix"), errors.toString());
        assertTrue(errors.contains("twice lists HULL_MULT more than once"), errors.toString());
        assertTrue(errors.contains("heavy entry \"@HULL_MULT:0\" needs a weight above zero"), errors.toString());
        assertTrue(errors.contains("id plate is already used on line 2"), errors.toString());
    }

    @Test
    void modifiersOnItemsThatAreNotUniqueNeedANameButUniquesDoNot() throws Exception {
        JSONArray modifiers = validModifiers()
                .put(modifier("HULL_PERCENT", "prefix", "HULL_PERCENT:1:2", ""))
                .put(modifier("TOP_SPEED_PERCENT", "prefix", "TOP_SPEED_PERCENT:1:2", ""));
        JSONArray hullItems = validHullItems()
                .put(poolItem("common", "@HULL_PERCENT", "", false))
                .put(poolItem("relic", "@TOP_SPEED_PERCENT", "", true));

        List<String> errors = errors(modifiers, validSubroutines(), hullItems, validImplicits());

        assertEquals(List.of("HULL_PERCENT rolls on items that are not unique, so it needs a name for their common names"), errors);
    }

    @Test
    void implicitsReferenceImplicitModifiersOnSectionsOnly() throws Exception {
        JSONArray implicits = new JSONArray()
                .put(implicit("subroutine", "@HYBRID_ARMOR_HULL"))
                .put(implicit("reactor", "@HULL_MULT"))
                .put(implicit("engine_room", "TOP_SPEED_PERCENT:5:10"))
                .put(implicit("bridge", "@HYBRID_ARMOR_HULL:5"))
                .put(implicit("bridge", ""));

        List<String> errors = errors(validModifiers(), validSubroutines(), implicits);

        assertTrue(errors.contains("\"subroutine\" is not a ship section"), errors.toString());
        assertTrue(errors.contains("reactor lists HULL_MULT in its implicit slot, but it is a prefix"), errors.toString());
        assertTrue(errors.contains("engine_room lists \"TOP_SPEED_PERCENT:5:10\" inline; reference a modifier as @ID"), errors.toString());
        assertTrue(errors.contains("bridge entry \"@HYBRID_ARMOR_HULL:5\" has a weight, but implicits always roll"), errors.toString());
        assertTrue(errors.contains("bridge is already listed on line 5"), errors.toString());
    }

    private static JSONObject taggedModifier(String id, String tags) throws JSONException {
        return modifier(id, "prefix", id + ":1:2", "Tagged").put(ItemModifiers.TAGS_COLUMN, tags);
    }

    private static List<Violation> tagViolations(JSONArray modifiers) throws JSONException {
        return check(modifiers, validSubroutines(), validHullItems(), validImplicits()).stream()
                .filter(violation -> violation.message().contains("tag")).toList();
    }

    private static List<String> messages(List<Violation> violations, Severity severity) {
        return violations.stream().filter(violation -> violation.severity() == severity).map(Violation::message).toList();
    }

    @Test
    void theShippedModifiersAllHaveATagsColumnAndNoTagBesideItsAncestor() throws Exception {
        for (String path : List.of(ItemModifiers.dataPath(), StarChartItems.MODIFIERS_PATH)) {
            JSONArray rows = HullItemRows.shippedRows(path);
            for (int i = 0; i < rows.length(); i++) {
                assertTrue(rows.getJSONObject(i).has(ItemModifiers.TAGS_COLUMN), path + " has no " + ItemModifiers.TAGS_COLUMN + " column");
            }
        }
        List<Violation> violations = ItemDataChecks.checkWithStarCharts(HullItemRows.shippedRows(ItemModifiers.dataPath()),
                HullItemRows.shippedRows(SubroutineDefinitions.dataPath()), HullItemRows.shippedRows(HullItem.definitionsPath()),
                HullItemRows.shippedRows(ItemImplicits.dataPath()), HullItemRows.shippedRows(StarChartItems.MODIFIERS_PATH),
                HullItemRows.shippedRows(StarChartDefinitions.DATA_PATH), HullItemRows.shippedRows(StarChartImplicits.DATA_PATH));

        assertEquals(List.of(), violations.stream().filter(violation -> violation.message().contains(ItemDataIntegrity.TAG_BESIDE_ANCESTOR)).toList());
    }

    @Test
    void modifierTagsAreShipThemeTagsOrNoneAlone() throws Exception {
        JSONArray modifiers = validModifiers()
                .put(taggedModifier("HULL_PERCENT", "hull"))
                .put(taggedModifier("TOP_SPEED_PERCENT", "none"))
                .put(taggedModifier("VENT_RATE_PERCENT", ""))
                .put(taggedModifier("ARMOR_FLAT", "plating"))
                .put(taggedModifier("FLUX_CAPACITY_PERCENT", "boss"))
                .put(taggedModifier("FLUX_DISSIPATION_PERCENT", "none;flux"));

        List<String> errors = messages(tagViolations(modifiers), Severity.ERROR);

        assertEquals(List.of("VENT_RATE_PERCENT has no tags; list its theme tags, or none for a tagless modifier",
                "ARMOR_FLAT lists the tag \"plating\", which is not in " + ThemeTags.PATH,
                "FLUX_CAPACITY_PERCENT lists the tag \"boss\", which is not a ship tag in " + ThemeTags.PATH,
                "FLUX_DISSIPATION_PERCENT lists none beside other tags; none marks a modifier with no tags"), errors);
    }

    @Test
    void aModifierRowWithoutATagsColumnIsLeftUntagged() throws Exception {
        assertEquals(List.of(), tagViolations(validModifiers().put(modifier("HULL_PERCENT", "prefix", "HULL_PERCENT:1:2", "Sturdy"))));
    }

    @Test
    void aTagBesideItsOwnAncestorIsOnlyAWarning() throws Exception {
        List<Violation> violations = tagViolations(validModifiers().put(taggedModifier("SHIELD_ARC_PERCENT", "defence;front_shield")));

        assertEquals(List.of(), messages(violations, Severity.ERROR));
        assertEquals(List.of("SHIELD_ARC_PERCENT lists the tag \"front_shield\" beside its ancestor \"defence\", which it already counts as"),
                messages(violations, Severity.WARNING));
    }

    private static List<Violation> prototypeViolations(JSONArray modifiers, JSONArray hullItems, JSONArray implicits, JSONArray prototypes)
            throws JSONException {
        ItemDataIntegrity integrity = new ItemDataIntegrity();
        integrity.checkModifiers(modifiers, ItemModifiers.dataPath());
        integrity.checkDefinitions(hullItems, HullItem.definitionsPath(), ItemType.HULL_ITEM);
        integrity.checkKindImplicits(implicits, ItemImplicits.dataPath());
        integrity.checkPrototypeImplicits(prototypes, PrototypeImplicits.dataPath(), hullItems, implicits);
        return integrity.finish();
    }

    private static JSONObject prototype(String base, String implicits) throws JSONException {
        return new JSONObject().put(PrototypeImplicits.BASE_COLUMN, base).put(PrototypeImplicits.IMPLICITS_COLUMN, implicits);
    }

    @Test
    void theShippedPrototypeImplicitsHaveNoErrorsAndCountAsUsed() throws Exception {
        List<Violation> violations = prototypeViolations(HullItemRows.shippedRows(ItemModifiers.dataPath()),
                HullItemRows.shippedRows(HullItem.definitionsPath()), HullItemRows.shippedRows(ItemImplicits.dataPath()),
                HullItemRows.shippedRows(PrototypeImplicits.dataPath()));

        assertEquals(List.of(), messages(violations, Severity.ERROR));
        assertTrue(violations.stream().noneMatch(violation -> violation.message().contains("_PROTOTYPE_IMPLICIT")), violations.toString());
    }

    @Test
    void prototypeImplicitsNeedARepeatableBaseAndEffectsOfTheirOwn() throws Exception {
        JSONArray modifiers = validModifiers()
                .put(modifier("HULL_FLAT_PROTOTYPE_IMPLICIT", "implicit", "HULL_FLAT:10:20", ""))
                .put(modifier("TOP_SPEED_PERCENT_PROTOTYPE_IMPLICIT", "implicit", "TOP_SPEED_PERCENT:5:10", ""));
        JSONArray hullItems = validHullItems()
                .put(hullItem("relic", "armor_plating", "", "").put("unique", "TRUE"))
                .put(hullItem("bolted_plate", "armor_plating", "", ""));
        JSONArray prototypes = new JSONArray()
                .put(prototype("plate", "@TOP_SPEED_PERCENT_PROTOTYPE_IMPLICIT;@HYBRID_ARMOR_HULL"))
                .put(prototype("plate", "@HULL_FLAT_PROTOTYPE_IMPLICIT"))
                .put(prototype("relic", "@HULL_FLAT_PROTOTYPE_IMPLICIT"))
                .put(prototype("bolted_plate", "@TOP_SPEED_PERCENT_PROTOTYPE_IMPLICIT"));

        List<String> errors = prototypeViolations(modifiers, hullItems, validImplicits(), prototypes).stream()
                .filter(violation -> violation.severity() == Severity.ERROR && violation.file().equals(PrototypeImplicits.dataPath()))
                .map(Violation::message).toList();

        assertEquals(List.of("plate lists HYBRID_ARMOR_HULL more than once",
                "plate is already listed on line 2",
                "\"relic\" is not a hull item base; prototypes need a non-unique hull item",
                "TOP_SPEED_PERCENT_PROTOTYPE_IMPLICIT is already a prototype implicit of plate"), errors);
    }

    @Test
    void unusedModifiersAreOnlyWarnings() throws Exception {
        JSONArray modifiers = validModifiers().put(modifier("HULL_PERCENT", "prefix", "HULL_PERCENT:1:2", "Sturdy"));

        List<Violation> violations = check(modifiers, validSubroutines(), validHullItems(), validImplicits());

        assertEquals(List.of(new Violation(Severity.WARNING, ItemModifiers.dataPath(), 5, "HULL_PERCENT is not used by any item or implicit")),
                violations);
    }
}
