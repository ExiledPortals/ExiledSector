package exiledsector.items.hull;

import com.fs.starfarer.api.Global;
import com.thoughtworks.xstream.XStream;
import exiledsector.ModTestSaves;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RetiredHullUpgradesTest {

    private static final String SHIP_WITH_SECTIONS = """
            <exiledSector.ShipSkillData>
              <allocatedNodeIds class="linked-hash-set"/>
              <level>0</level>
              <frameworkPoints>3</frameworkPoints>
              <unlockedSocketTypes>
                <string>bridge</string>
                <string>reactor</string>
              </unlockedSocketTypes>
              <frameworkItemsBySocketType class="linked-hash-map">
                <entry>
                  <string>bridge</string>
                  <string>socketable_1</string>
                </entry>
              </frameworkItemsBySocketType>
            </exiledSector.ShipSkillData>""";

    private static final String STORE_WITH_REFIT_SCHEMATICS = """
            <exiledSector.SocketableStore>
              <owned/>
              <refitSchematics class="linked-hash-map">
                <entry>
                  <string>MILITARY</string>
                  <int>2</int>
                </entry>
              </refitSchematics>
              <masterSchematics>1</masterSchematics>
            </exiledSector.SocketableStore>""";

    private static final String HULL_PATTERNS = """
            <linked-hash-map>
              <entry>
                <string>onslaught</string>
                <exiledsector.items.pattern.HullPattern>
                  <hullType>onslaught</hullType>
                  <patternShipId>pattern_ship</patternShipId>
                  <selectedSectionIds class="linked-hash-set">
                    <string>bridge</string>
                    <string>reactor</string>
                  </selectedSectionIds>
                  <followerNamesById class="linked-hash-map">
                    <entry>
                      <string>follower_1</string>
                      <string>ISS One</string>
                    </entry>
                    <entry>
                      <string>follower_2</string>
                      <string>ISS Two</string>
                    </entry>
                    <entry>
                      <string>follower_3</string>
                      <string>ISS Three</string>
                    </entry>
                  </followerNamesById>
                </exiledsector.items.pattern.HullPattern>
              </entry>
              <entry>
                <string>lasher</string>
                <exiledsector.items.pattern.HullPattern>
                  <hullType>lasher</hullType>
                  <patternShipId>other_pattern_ship</patternShipId>
                  <selectedSectionIds class="linked-hash-set">
                    <string>bridge</string>
                  </selectedSectionIds>
                  <followerNamesById class="linked-hash-map"/>
                </exiledsector.items.pattern.HullPattern>
              </entry>
            </linked-hash-map>""";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static XStream gameLike() {
        XStream xstream = ModTestSaves.withPlugin();
        xstream.ignoreUnknownElements();
        return xstream;
    }

    private static ShipSkillData shipWithSections() {
        return (ShipSkillData) gameLike().fromXML(SHIP_WITH_SECTIONS);
    }

    private static int feedstock() {
        return CraftingMaterials.forPlayer(Global.getSector().getPlayerFleet().getCargo()).count(ItemDisassembly.FEEDSTOCK_ITEM_ID);
    }

    @Test
    void clearingSectionsHandsBackTheirItemIdsAndLeavesTheShipBlank() {
        ShipSkillData shipData = shipWithSections();
        Map<String, ShipSkillData> ships = new LinkedHashMap<>();
        ships.put("ship", shipData);
        ships.put("plain", new ShipSkillData());
        int revisionBefore = shipData.revision();

        assertTrue(shipData.holdsRetiredHullUpgrades());
        assertEquals(List.of("socketable_1"), RetiredHullUpgrades.clearSections(ships));

        assertFalse(shipData.holdsRetiredHullUpgrades());
        assertNotEquals(revisionBefore, shipData.revision());
        assertTrue(shipData.isBlank());
        assertEquals(List.of(), RetiredHullUpgrades.clearSections(ships));
    }

    @Test
    void eachPatternRefundsFeedstockPerSelectedSectionPerFollower() {
        Object savedPatterns = gameLike().fromXML(HULL_PATTERNS);

        assertEquals(6 * RetiredHullUpgrades.FEEDSTOCK_PER_PATTERN_SOCKET, RetiredHullUpgrades.feedstockRefund(savedPatterns));
        assertEquals(0, RetiredHullUpgrades.feedstockRefund(null));
        assertEquals(0, RetiredHullUpgrades.feedstockRefund(Map.of()));
    }

    @Test
    void theRetirementRunsOnceAndClearsSectionsSchematicsAndPatterns() {
        Map<String, Object> persistentData = game.persistentData();
        ItemStore store = (ItemStore) gameLike().fromXML(STORE_WITH_REFIT_SCHEMATICS);
        persistentData.put(ItemStore.dataKey(), store);
        persistentData.put(RetiredHullUpgrades.HULL_PATTERNS_KEY, gameLike().fromXML(HULL_PATTERNS));
        ShipSkillData shipData = shipWithSections();
        game.cargo();
        game.luna().set(CraftingMaterials.STORE_FIELD_ID, true);
        int feedstockBefore = feedstock();

        assertTrue(store.holdsRetiredRefitSchematics());
        RetiredHullUpgrades.retireOnce(Global.getSector(), Map.of("ship", shipData));

        assertFalse(shipData.holdsRetiredHullUpgrades());
        assertFalse(store.holdsRetiredRefitSchematics());
        assertEquals(1, store.masterSchematicCount());
        assertNull(persistentData.get(RetiredHullUpgrades.HULL_PATTERNS_KEY));
        assertEquals(feedstockBefore + 6 * RetiredHullUpgrades.FEEDSTOCK_PER_PATTERN_SOCKET, feedstock());
        assertEquals(Boolean.TRUE, persistentData.get(RetiredHullUpgrades.DONE_KEY));

        persistentData.put(RetiredHullUpgrades.HULL_PATTERNS_KEY, gameLike().fromXML(HULL_PATTERNS));
        ShipSkillData loadedLater = shipWithSections();
        RetiredHullUpgrades.retireOnce(Global.getSector(), Map.of("ship", loadedLater));

        assertTrue(loadedLater.holdsRetiredHullUpgrades());
        assertEquals(feedstockBefore + 6 * RetiredHullUpgrades.FEEDSTOCK_PER_PATTERN_SOCKET, feedstock());
    }

    @Test
    void aGameWithoutHullUpgradesIsOnlyMarkedDone() {
        ShipSkillData shipData = new ShipSkillData();

        RetiredHullUpgrades.retireOnce(Global.getSector(), Map.of("ship", shipData));

        assertTrue(shipData.isBlank());
        assertEquals(Boolean.TRUE, game.persistentData().get(RetiredHullUpgrades.DONE_KEY));
    }
}
