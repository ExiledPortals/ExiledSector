package exiledsector.skills.loader;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.i18n.StyledText;
import exiledsector.skills.ShipHullSizes;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.unlock.BlueprintCategory;
import exiledsector.skills.unlock.UnlockCondition;
import exiledsector.skills.unlock.UnlockConditionType;
import exiledsector.testkit.TestGame;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class SkillTypeLoaderTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void parsesAllFieldsIncludingEffectsList() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ {"
                + "\"id\": \"hull\","
                + "\"name\": \"Reinforced Hull\","
                + "\"icon\": \"graphics/hullmods/reinforced_bulkheads.png\","
                + "\"effects\": [ { \"effect\": \"HULL_PERCENT\", \"magnitude\": 10 }, { \"effect\": \"ARMOR_PERCENT\", \"magnitude\": 15 } ]"
                + "} ] }");

        Map<String, SkillType> types = SkillTypeLoader.parseSkillTypes(root);

        SkillType hull = types.get("hull");
        assertEquals("Reinforced Hull", hull.getDisplayName());
        assertEquals("graphics/hullmods/reinforced_bulkheads.png", hull.getIconPath());
        assertEquals(2, hull.getEffects().size());
        assertEquals(DefenseSkillEffect.HULL_PERCENT, hull.getEffects().get(0).effect());
        assertEquals(10f, hull.getEffects().get(0).magnitude());
        assertEquals(DefenseSkillEffect.ARMOR_PERCENT, hull.getEffects().get(1).effect());
    }

    private static SkillType loadType(String extraFields) throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ { \"id\": \"t\", \"name\": \"T\", \"icon\": \"a.png\"" + extraFields + " } ] }");
        return SkillTypeLoader.parseSkillTypes(root).get("t");
    }

    static Stream<Arguments> bareTypeDefaults() {
        return Stream.of(
                Arguments.of("no effects", (Function<SkillType, Object>) SkillType::getEffects, List.of()),
                Arguments.of("small tier", (Function<SkillType, Object>) SkillType::getTier, SkillTier.SMALL),
                Arguments.of("no vanilla hull mod", (Function<SkillType, Object>) SkillType::getVanillaHullModId, null),
                Arguments.of("no choice options", (Function<SkillType, Object>) SkillType::getChoiceOptionIds, List.of()),
                Arguments.of("not a choice", (Function<SkillType, Object>) SkillType::isChoice, false),
                Arguments.of("no exclusive hull mods", (Function<SkillType, Object>) SkillType::getExclusiveAndOwnHullModIds, List.of()),
                Arguments.of("no required hull sizes", (Function<SkillType, Object>) SkillType::getRequiredHullSizes, Set.of()),
                Arguments.of("allows every hull size", (Function<SkillType, Object>) type -> ShipHullSizes.ORDER.stream().allMatch(type::allowsHullSize), true),
                Arguments.of("no exclusive skill types", (Function<SkillType, Object>) SkillType::getExclusiveSkillTypeIds, List.of()),
                Arguments.of("never locked", (Function<SkillType, Object>) SkillType::getUnlockConditions, List.of()),
                Arguments.of("no tags", (Function<SkillType, Object>) SkillType::getTags, List.of()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("bareTypeDefaults")
    void aTypeWithOnlyIdNameAndIconGetsTheDefault(String defaultName, Function<SkillType, Object> read, Object expected) throws Exception {
        assertEquals(expected, read.apply(loadType("")));
    }

    static Stream<Arguments> orderedListFields() {
        return Stream.of(
                Arguments.of("choice options keep their order", "options", (Function<SkillType, Object>) SkillType::getChoiceOptionIds, List.of("b", "a", "c")),
                Arguments.of("choice options make a choice", "options", (Function<SkillType, Object>) SkillType::isChoice, true),
                Arguments.of("exclusive hull mods keep their order", "exclusiveHullMods", (Function<SkillType, Object>) SkillType::getExclusiveAndOwnHullModIds, List.of("b", "a", "c")),
                Arguments.of("exclusive skill types keep their order", "exclusiveSkillTypes", (Function<SkillType, Object>) SkillType::getExclusiveSkillTypeIds, List.of("b", "a", "c")),
                Arguments.of("tags keep their order", "tags", (Function<SkillType, Object>) SkillType::getTags, List.of("b", "a", "c")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("orderedListFields")
    void parsesAListFieldInOrder(String caseName, String jsonKey, Function<SkillType, Object> read, Object expected) throws Exception {
        assertEquals(expected, read.apply(loadType(", \"" + jsonKey + "\": [\"b\", \"a\", \"c\"]")));
    }

    @Test
    void parsesTierAndVanillaHullModFields() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ {"
                + "\"id\": \"escort_package\","
                + "\"name\": \"Escort Package\","
                + "\"icon\": \"graphics/icons/notable_hullmods/escort_package.png\","
                + "\"tier\": \"NOTABLE\","
                + "\"vanillaHullMod\": \"escort_package\""
                + "} ] }");

        SkillType escortPackage = SkillTypeLoader.parseSkillTypes(root).get("escort_package");

        assertEquals(SkillTier.NOTABLE, escortPackage.getTier());
        assertEquals("escort_package", escortPackage.getVanillaHullModId());
        assertTrue(escortPackage.getEffects().isEmpty());
    }

    @Test
    void parsesEffectTextLines() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ {"
                + "\"id\": \"hull\","
                + "\"name\": \"Hull\","
                + "\"icon\": \"a.png\","
                + "\"effectText\": [\"Holds one subroutine.\", \"Ctrl-click to travel.\"]"
                + "} ] }");

        SkillType hull = SkillTypeLoader.parseSkillTypes(root).get("hull");

        assertEquals(List.of("Holds one subroutine.", "Ctrl-click to travel."), hull.getEffectTextLines().stream().map(StyledText::plain).toList());
    }

    @Test
    void integratedEffectTextReplacesTheTypesOnlyWhenIntegrated() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ {"
                + "\"id\": \"crabs\", \"name\": \"Crabs\", \"icon\": \"a.png\","
                + "\"effectText\": [\"Smells of the sea.\"],"
                + "\"integrated\": { \"effectText\": [\"The crabs eat what the crew won't.\"] }"
                + "}, {"
                + "\"id\": \"plain\", \"name\": \"Plain\", \"icon\": \"a.png\","
                + "\"effectText\": [\"Smells of the sea.\"],"
                + "\"integrated\": {}"
                + "} ] }");

        Map<String, SkillType> types = SkillTypeLoader.parseSkillTypes(root);

        assertEquals(List.of("Smells of the sea."), plainLines(types.get("crabs").getEffectTextLines(false)));
        assertEquals(List.of("The crabs eat what the crew won't."), plainLines(types.get("crabs").getEffectTextLines(true)));
        assertEquals(List.of("Smells of the sea."), plainLines(types.get("plain").getEffectTextLines(true)));
    }

    private static List<String> plainLines(List<StyledText> lines) {
        return lines.stream().map(StyledText::plain).toList();
    }

    @Test
    void parsesBothFlavourTextsAndTreatsBlankAsNone() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ {"
                + "\"id\": \"hull\","
                + "\"name\": \"Hull\","
                + "\"icon\": \"a.png\","
                + "\"flavour\": \"Steel remembers.\","
                + "\"flavourAutomated\": \"The core logs the steel.\""
                + "}, {"
                + "\"id\": \"armor\","
                + "\"name\": \"Armor\","
                + "\"icon\": \"b.png\","
                + "\"flavour\": \"  \","
                + "\"flavourAutomated\": \"  \""
                + "} ] }");

        Map<String, SkillType> types = SkillTypeLoader.parseSkillTypes(root);

        assertEquals("Steel remembers.", types.get("hull").getFlavourText());
        assertNull(types.get("armor").getFlavourText());
        assertEquals("The core logs the steel.", types.get("hull").getAutomatedFlavourText());
        assertNull(types.get("armor").getAutomatedFlavourText());
    }

    @Test
    void parsesRequiredHullSizesAndIgnoresNamesThatAreNotShipHullSizes() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ {"
                + "\"id\": \"escort\","
                + "\"name\": \"Escort\","
                + "\"icon\": \"a.png\","
                + "\"requiredHullSizes\": [\"CRUISER\", \"DESTROYER\", \"FIGHTER\", \"BATTLESHIP\"]"
                + "} ] }");

        SkillType escort = SkillTypeLoader.parseSkillTypes(root).get("escort");

        assertEquals(Set.of(HullSize.DESTROYER, HullSize.CRUISER), escort.getRequiredHullSizes());
        assertTrue(escort.allowsHullSize(HullSize.DESTROYER));
        assertFalse(escort.allowsHullSize(HullSize.FRIGATE));
        assertFalse(escort.allowsHullSize(HullSize.CAPITAL_SHIP));
    }

    @Test
    void vanillaHullModIsImplicitlyExclusiveWithItself() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ {"
                + "\"id\": \"escort_package\","
                + "\"name\": \"Escort Package\","
                + "\"icon\": \"a.png\","
                + "\"vanillaHullMod\": \"escort_package\""
                + "} ] }");

        SkillType escortPackage = SkillTypeLoader.parseSkillTypes(root).get("escort_package");

        assertEquals(1, escortPackage.getExclusiveAndOwnHullModIds().size());
        assertEquals("escort_package", escortPackage.getExclusiveAndOwnHullModIds().get(0));
    }

    static Stream<Arguments> unlockConditionKinds() {
        return Stream.of(
                Arguments.of("blueprint", "{ \"type\": \"blueprint\", \"category\": \"hullmod\", \"id\": \"escort_package\" }",
                        UnlockCondition.blueprint(BlueprintCategory.HULLMOD, "escort_package")),
                Arguments.of("character stat", "{ \"type\": \"characterStat\", \"statId\": \"has_neural_link\" }",
                        UnlockCondition.characterStat("has_neural_link")),
                Arguments.of("minimum ship level", "{ \"type\": \"minShipLevel\", \"level\": 15 }", UnlockCondition.minShipLevel(15)),
                Arguments.of("memory flag", "{ \"type\": \"memoryFlag\", \"key\": \"$playerCanUseGates\" }",
                        UnlockCondition.memoryFlag("$playerCanUseGates")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unlockConditionKinds")
    void parsesEachUnlockConditionKind(String kind, String conditionJson, UnlockCondition expected) throws Exception {
        List<UnlockCondition> conditions = loadType(", \"unlockConditions\": [ " + conditionJson + " ]").getUnlockConditions();

        assertEquals(1, conditions.size());
        assertEquals(describe(expected), describe(conditions.get(0)));
    }

    private static String describe(UnlockCondition condition) {
        return condition.getType() + " " + condition.getBlueprintCategory() + " " + condition.getKey() + " " + condition.getMinLevel();
    }

    @Test
    void parsesMultipleUnlockConditionsInOrder() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ {"
                + "\"id\": \"neural_interface\","
                + "\"name\": \"Neural Interface\","
                + "\"icon\": \"a.png\","
                + "\"unlockConditions\": ["
                + "  { \"type\": \"blueprint\", \"category\": \"hullmod\", \"id\": \"neural_interface\" },"
                + "  { \"type\": \"characterStat\", \"statId\": \"has_neural_link\" }"
                + "]"
                + "} ] }");

        SkillType type = SkillTypeLoader.parseSkillTypes(root).get("neural_interface");

        List<UnlockCondition> conditions = type.getUnlockConditions();
        assertEquals(2, conditions.size());
        assertEquals(UnlockConditionType.BLUEPRINT, conditions.get(0).getType());
        assertEquals(UnlockConditionType.CHARACTER_STAT, conditions.get(1).getType());
    }

    @Test
    void aDuplicateIdOverwritesTheEarlierDefinitionInsteadOfBeingRejected() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": ["
                + "{\"id\": \"a\", \"name\": \"First\", \"icon\": \"a.png\"},"
                + "{\"id\": \"a\", \"name\": \"Second\", \"icon\": \"a.png\"}"
                + "] }");

        Map<String, SkillType> types = SkillTypeLoader.parseSkillTypes(root);

        assertEquals(1, types.size());
        assertEquals("Second", types.get("a").getDisplayName());
    }

    @Test
    void readsTheModuleShareOverrideAndFallsBackToAutoWhenMissingOrUnknown() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": ["
                + "{\"id\": \"all\", \"name\": \"A\", \"icon\": \"a.png\", \"moduleShare\": \"all\", \"effects\": [ { \"effect\": \"FLUX_CAPACITY_PERCENT\", \"magnitude\": 10 } ]},"
                + "{\"id\": \"none\", \"name\": \"N\", \"icon\": \"a.png\", \"moduleShare\": \"none\", \"effects\": [ { \"effect\": \"FLUX_CAPACITY_PERCENT\", \"magnitude\": 10 } ]},"
                + "{\"id\": \"unknown\", \"name\": \"U\", \"icon\": \"a.png\", \"moduleShare\": \"half\", \"effects\": [ { \"effect\": \"FLUX_CAPACITY_PERCENT\", \"magnitude\": 10 } ]},"
                + "{\"id\": \"missing\", \"name\": \"M\", \"icon\": \"a.png\", \"effects\": [ { \"effect\": \"FLUX_CAPACITY_PERCENT\", \"magnitude\": 10 } ]}"
                + "] }");

        Map<String, SkillType> types = SkillTypeLoader.parseSkillTypes(root);

        assertTrue(types.get("all").sharesWithModules(HullSize.CRUISER, false));
        assertFalse(types.get("none").sharesWithModules(HullSize.CRUISER, false));
        assertTrue(types.get("unknown").sharesWithModules(HullSize.CRUISER, false));
        assertTrue(types.get("missing").sharesWithModules(HullSize.CRUISER, false));
    }

    private static Float temporarySecondsFor(String extraFields) throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ {"
                + "\"id\": \"burst\", \"name\": \"Burst\", \"icon\": \"a.png\","
                + "\"temporaryAfterDeploymentSeconds\": 30,"
                + extraFields
                + "} ] }");
        return SkillTypeLoader.parseSkillTypes(root).get("burst").getTemporaryAfterDeploymentSeconds();
    }

    static Stream<Arguments> temporaryGatingCases() {
        return Stream.of(
                Arguments.of("kept when every effect supports it", "\"effects\": [ { \"effect\": \"TOP_SPEED_PERCENT\", \"magnitude\": 10 } ]", 30f),
                Arguments.of("dropped when the type places phantom hull mods", "\"effects\": [ { \"effect\": \"TOP_SPEED_PERCENT\", \"magnitude\": 10 } ],"
                        + "\"phantomHullMods\": [ \"safetyoverrides\" ]", null),
                Arguments.of("dropped when an effect cannot be gated", "\"effects\": [ { \"effect\": \"TOP_SPEED_PERCENT\", \"magnitude\": 10 },"
                        + "{ \"effect\": \"PD_IGNORES_DECOY_FLARES\", \"magnitude\": 1 } ]", null),
                Arguments.of("dropped for stats the game only reads when the ship is built", "\"effects\": [ { \"effect\": \"HULL_PERCENT\", \"magnitude\": 10 } ]", null),
                Arguments.of("dropped when a hull size effect cannot be gated", "\"hullSizeEffects\": [ { \"effect\": \"PD_IGNORES_DECOY_FLARES\","
                        + "\"frigate\": 1, \"destroyer\": 1, \"cruiser\": 1, \"capitalShip\": 1 } ]", null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("temporaryGatingCases")
    void temporaryGating(String caseName, String extraFields, Float expectedSeconds) throws Exception {
        assertEquals(expectedSeconds, temporarySecondsFor(extraFields));
    }

    @Test
    void phantomHullModsAreParsedAndCountAsExclusive() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": [ { \"id\": \"so\", \"name\": \"SO\", \"icon\": \"a.png\","
                + "\"phantomHullMods\": [ \"safetyoverrides\" ] } ] }");

        SkillType type = SkillTypeLoader.parseSkillTypes(root).get("so");

        assertEquals(List.of("safetyoverrides"), type.getPhantomHullModIds());
        assertEquals(List.of("safetyoverrides"), type.getExclusiveAndOwnHullModIds());
    }

    @Test
    void anUnreadableDataFileLoadsNoTypesInsteadOfCrashing() throws Exception {
        when(game.settings().loadJSON("data/skilltrees/skill_types.json")).thenThrow(new IOException("missing"));

        SkillTypeLoader.LoadedTypes loaded = SkillTypeLoader.loadAll();

        assertTrue(loaded.typesById().isEmpty());
        assertEquals(0, loaded.declaredTypeCount());
    }

    @Test
    void typesWithABadFieldAreSkippedAndTheRestStillLoad() throws Exception {
        JSONObject root = new JSONObject("{ \"skillTypes\": ["
                + "{\"id\": \"good_a\", \"name\": \"Good A\", \"icon\": \"a.png\"},"
                + "{\"id\": \"bad_effect\", \"name\": \"Bad\", \"icon\": \"a.png\","
                + " \"effects\": [ { \"effect\": \"NOT_AN_EFFECT\", \"magnitude\": 1 } ]},"
                + "{\"id\": \"bad_tier\", \"name\": \"Bad\", \"icon\": \"a.png\", \"tier\": \"ENORMOUS\"},"
                + "{\"id\": \"bad_unlock\", \"name\": \"Bad\", \"icon\": \"a.png\","
                + " \"unlockConditions\": [ { \"type\": \"teleport\" } ]},"
                + "{\"id\": \"no_name\", \"icon\": \"a.png\"},"
                + "\"not_an_object\","
                + "{\"id\": \"good_b\", \"name\": \"Good B\", \"icon\": \"a.png\"}"
                + "] }");

        assertEquals(List.of("good_a", "good_b"), List.copyOf(SkillTypeLoader.parseSkillTypes(root).keySet()));
    }
}
