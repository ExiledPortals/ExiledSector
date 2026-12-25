package exiledsector.skills.integration;

import com.thoughtworks.xstream.XStream;
import exiledsector.ModTestSaves;
import exiledsector.items.schematic.DeintegrationSchematic;
import exiledsector.testkit.TestGame;
import exiledsector.skills.shiptree.ShipSkillData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class IntegrationRefundSavesTest {

    private static final String SHIP_SAVED_BEFORE_COSTS_WERE_RECORDED = """
            <exiledSector.ShipSkillData>
              <allocatedNodeIds class="linked-hash-set"/>
              <level>0</level>
              <integratedNodeIds class="linked-hash-set">
                <string>a_1</string>
                <string>b_1</string>
                <string>c_1</string>
              </integratedNodeIds>
            </exiledSector.ShipSkillData>""";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static XStream gameLike() {
        XStream xstream = ModTestSaves.withPlugin();
        xstream.ignoreUnknownElements();
        return xstream;
    }

    private void useCostMode(String option) {
        game.luna().set(IntegrationCostSetting.FIELD_ID, option);
        IntegrationCostSetting.reloadSettings();
    }

    @Test
    void aShipSavedBeforeCostsWereRecordedLoadsAndIsRefundedAtTodaysPrices() {
        ShipSkillData loaded = (ShipSkillData) gameLike().fromXML(SHIP_SAVED_BEFORE_COSTS_WERE_RECORDED);

        assertEquals(Set.of("a_1", "b_1", "c_1"), loaded.getIntegratedNodeIds());
        assertNull(loaded.storyPointsSpentIntegrating("a_1"));
        assertEquals(1 + 2 + 4, DeintegrationSchematic.refundFor(loaded));
    }

    @Test
    void theStoryPointsSpentSurviveASaveAndLoad() {
        useCostMode(IntegrationCostSetting.STATIC);
        ShipSkillData shipData = new ShipSkillData();
        shipData.integrate("a_1", IntegratedNodes.nextCost(shipData));
        shipData.integrate("b_1", IntegratedNodes.nextCost(shipData));
        XStream xstream = gameLike();

        ShipSkillData loaded = (ShipSkillData) xstream.fromXML(xstream.toXML(shipData));
        useCostMode(IntegrationCostSetting.EXPONENTIAL);

        assertEquals(4, DeintegrationSchematic.refundFor(loaded));
    }
}
