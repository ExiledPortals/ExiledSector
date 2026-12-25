package exiledsector.skills.allocation;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.testkit.TestGame;
import exiledsector.skills.HullSizeSkillEffect;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTypeEffect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AllocatedSkillEffectsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void includesHullSizeScaledEffectsNotJustFlatEffects() {
        HullSizeSkillEffect hullSizeEffect = new HullSizeSkillEffect(DefenseSkillEffect.ARMOR_PERCENT, 5f, 10f, 15f, 20f);
        SkillNode node = node("hull_1", type("hull", SkillTier.SMALL)
                .effects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f)))
                .hullSizeEffects(List.of(hullSizeEffect))
                .build());

        ShipSkillData data = ShipSkillDataManager.get("ship-a");
        ShipTrees.allocate(data, node, 1);

        List<SkillEffect> effects = AllocatedSkillEffects.forData(data, HullSize.CRUISER);

        assertTrue(effects.contains(DefenseSkillEffect.HULL_PERCENT));
        assertTrue(effects.contains(DefenseSkillEffect.ARMOR_PERCENT));
    }

    @Test
    void appliesTheOwnEffectsOfANodeBackedByAVanillaHullMod() {
        SkillNode node = node("hull_1", type("hull", SkillTier.SMALL)
                .effects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f)))
                .vanillaHullModId("some_vanilla_hullmod")
                .build());

        ShipSkillData data = ShipSkillDataManager.get("ship-a");
        ShipTrees.allocate(data, node, 1);

        List<SkillEffect> effects = AllocatedSkillEffects.forData(data, HullSize.CRUISER);

        assertTrue(effects.contains(DefenseSkillEffect.HULL_PERCENT));
    }

    @Test
    void returnsAnEmptyListWhenNothingIsAllocated() {
        List<SkillEffect> effects = AllocatedSkillEffects.forData(ShipSkillDataManager.get("ship-a"), HullSize.FRIGATE);

        assertEquals(0, effects.size());
    }
}
