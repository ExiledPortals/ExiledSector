package exiledsector.effects;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.terrain.DebrisFieldTerrainPlugin;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.items.drop.SalvageSiteDrops;
import exiledsector.items.drop.CraftingDrops;
import exiledsector.items.TestItemRows;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ItemSalvageListenerTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private MockedStatic<Misc> miscMock;
    private final ItemSalvageListener listener = new ItemSalvageListener();

    @BeforeEach
    void setUp() throws Exception {
        miscMock = Mockito.mockStatic(Misc.class);
        miscMock.when(() -> Misc.getSalvageSeed(any())).thenReturn(42L);
        TestItemRows.register(new JSONArray().put(new JSONObject().put("id", "volume_subroutine").put("kind", "MODSPEC_CACHE")
                .put("rarity", "10")));
        SalvageSiteDrops.register(new JSONArray()
                .put(new JSONObject().put("site", "station_research").put("chances", "1").put("hullItemUniqueChance", "0")));
        TestCsv.serve(game.settings(), "item", CraftingDrops.DATA_PATH, ProjectFiles.csvRows(CraftingDrops.DATA_PATH));
        CraftingDrops.load();
    }

    @AfterEach
    void tearDown() {
        miscMock.close();
    }

    private static SectorEntityToken site(String customEntityType, String override) {
        Map<String, Object> values = new HashMap<>();
        if (override != null) {
            values.put(MemFlags.SALVAGE_SPEC_ID_OVERRIDE, override);
        }
        MemoryAPI memory = mock(MemoryAPI.class);
        when(memory.contains(anyString())).thenAnswer(call -> values.containsKey(call.<String>getArgument(0)));
        when(memory.getString(anyString())).thenAnswer(call -> (String) values.get(call.<String>getArgument(0)));
        when(memory.getBoolean(anyString())).thenAnswer(call -> Boolean.TRUE.equals(values.get(call.<String>getArgument(0))));
        Mockito.doAnswer(call -> values.put(call.getArgument(0), call.getArgument(1))).when(memory).set(anyString(), any());
        SectorEntityToken entity = mock(SectorEntityToken.class);
        when(entity.getCustomEntityType()).thenReturn(customEntityType);
        when(entity.getMemoryWithoutUpdate()).thenReturn(memory);
        return entity;
    }

    private static InteractionDialogAPI dialogFor(SectorEntityToken target) {
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(dialog.getInteractionTarget()).thenReturn(target);
        return dialog;
    }

    @Test
    void aListedSiteAddsItsHullItemsToTheLootOnce() {
        SectorEntityToken station = site("station_research", null);
        CargoAPI loot = mock(CargoAPI.class);

        listener.reportAboutToShowLootToPlayer(loot, dialogFor(station));
        listener.reportAboutToShowLootToPlayer(loot, dialogFor(station));

        verify(loot, times(1)).addSpecial(any(), Mockito.eq(1f));
    }

    private static SectorEntityToken scavengedDebris(DebrisFieldTerrainPlugin.DebrisFieldSource source) {
        SectorEntityToken debris = site(Entities.DEBRIS_FIELD_SHARED, null);
        DebrisFieldTerrainPlugin.DebrisFieldParams params = new DebrisFieldTerrainPlugin.DebrisFieldParams(200f, 1f, 10f, 5f);
        params.source = source;
        DebrisFieldTerrainPlugin field = mock(DebrisFieldTerrainPlugin.class);
        when(field.getParams()).thenReturn(params);
        when(debris.getMemoryWithoutUpdate().get(MemFlags.SALVAGE_DEBRIS_FIELD)).thenReturn(field);
        return debris;
    }

    @Test
    void aChartDebrisRingRollsItsSalvageOnceOnTheFieldsOwnMemory() throws Exception {
        SalvageSiteDrops.register(new JSONArray().put(new JSONObject().put("site", Entities.DEBRIS_FIELD_SHARED).put("chances", "1")
                .put("hullItemUniqueChance", "0").put("feedstockMin", "5").put("feedstockMax", "5")));
        SectorEntityToken ring = scavengedDebris(DebrisFieldTerrainPlugin.DebrisFieldSource.MIXED);
        CargoAPI loot = mock(CargoAPI.class);

        listener.reportAboutToShowLootToPlayer(loot, dialogFor(ring));
        listener.reportAboutToShowLootToPlayer(loot, dialogFor(ring));

        verify(ring.getMemoryWithoutUpdate(), times(1)).set(ItemSalvageListener.ROLLED_KEY, true);
        assertFalse(ItemSalvageListener.canShowcase(ring));
    }

    private static JSONObject anchor(String id, String volume) throws Exception {
        return new JSONObject().put("id", id).put("volume", volume).put("exit_node", volume + "_exit").put("name", id);
    }
}
