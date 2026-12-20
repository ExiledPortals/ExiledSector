package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.LocationAPI;
import exiledsector.items.ItemData;
import exiledsector.items.ItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.loot.DropOrigin;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

class ChartWeaponShapeTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void biomesAndAnomaliesDoNotShapeAnUnlockedWeapon() {
        ItemData weapon = ItemData.rolled(TestItemDefinition.definition("weapon_common").type(ItemType.WEAPON).build(), 1L);

        assertSame(weapon, StarChartLootSource.INSTANCE.shape(weapon, DropOrigin.BATTLE, mock(LocationAPI.class)));
    }
}
