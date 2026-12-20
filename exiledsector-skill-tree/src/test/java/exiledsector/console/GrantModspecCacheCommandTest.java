package exiledsector.console;

import exiledsector.items.ItemData;
import exiledsector.items.TestItemRows;
import exiledsector.items.subroutine.ModspecCaches;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineKind;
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
class GrantModspecCacheCommandTest {

    private ConsoleFixture fixture;

    @BeforeEach
    void setUp() throws Exception {
        fixture = new ConsoleFixture();
        JSONArray rows = new JSONArray()
                .put(subroutine("contraband_modspec_cache", SubroutineKind.MODSPEC_CACHE.id()))
                .put(subroutine("doctrine_archive_hegemony", SubroutineDefinitions.DOCTRINE_ARCHIVE_KIND));
        TestItemRows.register(rows);
        ModspecCaches.register(rows);
    }

    @AfterEach
    void tearDown() {
        fixture.close();
    }

    private static JSONObject subroutine(String id, String kindText) throws Exception {
        return new JSONObject().put("id", id).put("name", id).put("rarity", "10").put("kind", kindText);
    }

    @Test
    void withNoArgumentItAddsOneCache() {
        assertEquals(CommandResult.SUCCESS, new GrantModspecCacheCommand(new Random(3L)).runCommand("", CommandContext.CAMPAIGN_MAP));

        assertEquals(List.of("contraband_modspec_cache"), fixture.granted(1).stream().map(ItemData::definitionId).toList());
    }

    @Test
    void anArgumentIsRejectedWithoutAddingAnything() {
        assertEquals(CommandResult.BAD_SYNTAX, new GrantModspecCacheCommand(new Random(3L)).runCommand("3", CommandContext.CAMPAIGN_MAP));

        fixture.verifyNothingGranted();
    }
}
