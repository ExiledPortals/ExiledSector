package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcStockMountsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void stockMountsCountShipVariantsAndNeverFighterVariants() {
        WeaponSpecAPI lightMortar = TestWeaponSpec.weapon("lightmortar").build();
        game.variants(TestVariant.variant().hullVariantId("wolf_CS").hullSpec(TestHullSpec.hullSpec("wolf").hullSize(HullSize.FRIGATE).build())
                        .weapon("left", lightMortar).weapon("right", lightMortar).build(),
                TestVariant.variant().hullVariantId("talon_Interceptor").hullSpec(TestHullSpec.hullSpec("talon").hullSize(HullSize.FIGHTER).build())
                        .weapon("gun", lightMortar).build());

        assertEquals(Map.of("lightmortar", 2), NpcStockMounts.onHulls(Set.of("wolf", "talon")));
        assertEquals(Map.of(), NpcStockMounts.onHulls(Set.of("talon")));
    }
}
