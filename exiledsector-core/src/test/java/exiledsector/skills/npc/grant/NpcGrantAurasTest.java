package exiledsector.skills.npc.grant;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcGrantAurasTest {

    @Test
    void anAuraCarriesEveryLineOfItsHullItemAtItsMiddleRollForTheHullSize() {
        ItemDefinitions.register(List.of(TestItemDefinition.definition("unique_haste").name("Haste").unique()
                .uniqueModifiers(PoolEntry.of(ModifierSlot.UNIQUE, "AURA_TOP_SPEED_PERCENT", 2.5f, 2.5f, 1f),
                        PoolEntry.of(ModifierSlot.UNIQUE, "AURA_MANEUVERABILITY_PERCENT", 2f, 4f, 1f),
                        PoolEntry.of(ModifierSlot.UNIQUE, "NOT_AN_EFFECT", 1f, 1f, 1f)).build()));

        List<SkillTypeEffect> effects = NpcGrantAuras.effects("unique_haste", HullSize.CRUISER);

        assertEquals(List.of(new SkillTypeEffect(SkillEffect.byName("AURA_TOP_SPEED_PERCENT"), 2.5f),
                new SkillTypeEffect(SkillEffect.byName("AURA_MANEUVERABILITY_PERCENT"), 3f)), effects);
        assertTrue(NpcGrantAuras.effects("unique_missing", HullSize.CRUISER).isEmpty());
        assertTrue(NpcGrantAuras.effects(null, HullSize.CRUISER).isEmpty());
        assertEquals("Haste", NpcGrantAuras.displayName("unique_haste"));
        assertEquals("unique_missing", NpcGrantAuras.displayName("unique_missing"));
        assertTrue(NpcGrantAuras.available("unique_haste"));
        assertFalse(NpcGrantAuras.available("unique_missing"));
    }
}
