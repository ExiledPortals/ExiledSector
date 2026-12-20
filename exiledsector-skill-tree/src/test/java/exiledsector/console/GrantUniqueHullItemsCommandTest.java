package exiledsector.console;

import exiledsector.items.TestItemRows;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.testkit.RecordedKitMocks;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lazywizard.console.BaseCommand.CommandContext;
import org.lazywizard.console.BaseCommand.CommandResult;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

@RecordedKitMocks
class GrantUniqueHullItemsCommandTest {

    private ConsoleFixture fixture;

    @BeforeEach
    void setUp() {
        fixture = new ConsoleFixture();
    }

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    private static JSONObject definition(String id, boolean unique) throws Exception {
        JSONObject row = new JSONObject().put("id", id).put("section", "crew_quarters").put("unique", Boolean.toString(unique));
        return unique ? row.put(ItemDefinition.UNIQUE_LINES_COLUMN, "HULL_MULT:4:6; ARMOR_PERCENT:6:9")
                : row.put("prefixes", "HULL_MULT:4:6").put("suffixes", "ARMOR_PERCENT:6:9");
    }

    @Test
    void itAddsOneCopyOfEachUniqueAndNothingElse() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(definition("basic", false))
                .put(definition("first_unique", true))
                .put(definition("second_unique", true)));

        assertEquals(CommandResult.SUCCESS, new GrantUniqueHullItemsCommand(new Random(3L)).runCommand("", CommandContext.CAMPAIGN_MAP));

        assertEquals(List.of("first_unique", "second_unique"), fixture.granted(2).stream().map(ItemData::definitionId).sorted().toList());
    }

    @Test
    void withNoUniquesDefinedItReportsAnError() throws Exception {
        TestItemRows.register(new JSONArray().put(definition("basic", false)));

        assertEquals(CommandResult.ERROR, new GrantUniqueHullItemsCommand().runCommand("", CommandContext.CAMPAIGN_MAP));
        fixture.verifyNothingGranted();
    }

    @Test
    void argumentsAreRejected() {
        assertEquals(CommandResult.BAD_SYNTAX, new GrantUniqueHullItemsCommand().runCommand("5", CommandContext.CAMPAIGN_MAP));
        fixture.verifyNothingGranted();
    }
}
