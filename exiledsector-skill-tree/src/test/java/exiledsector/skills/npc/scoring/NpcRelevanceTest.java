package exiledsector.skills.npc.scoring;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.ClearedSkillTreeExtension;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(ClearedSkillTreeExtension.class)
class NpcRelevanceTest {

    private static final ShipProfile BALLISTIC_FRIGATE =
            ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();

    @Test
    void focusMultipliesTheShipsOwnTagWeights() {
        NpcRelevance plain = NpcRelevance.of(BALLISTIC_FRIGATE, Set.of());
        NpcRelevance focused = NpcRelevance.of(BALLISTIC_FRIGATE, Set.of(), List.of(Map.of("ballistic", 2f, "strikecraft", 3f)));

        assertEquals(plain.of(List.of("ballistic")) * 2f, focused.of(List.of("ballistic")), 0.001f);
        assertEquals(plain.of(List.of("strikecraft")) * 3f, focused.of(List.of("strikecraft")), 0.001f);
        assertEquals(plain.of(List.of("flux")), focused.of(List.of("flux")), 0.001f);
    }

    @Test
    void eachFocusSourceAppliesItsStrongestMatchAndSourcesMultiply() {
        NpcRelevance plain = NpcRelevance.of(BALLISTIC_FRIGATE, Set.of());
        NpcRelevance faction = NpcRelevance.of(BALLISTIC_FRIGATE, Set.of(), List.of(Map.of("armour", 2f, "hull", 1.5f)));
        NpcRelevance factionAndSystem = NpcRelevance.of(BALLISTIC_FRIGATE, Set.of(),
                List.of(Map.of("armour", 2f, "hull", 1.5f), Map.of("hull", 3f)));
        List<String> armourAndHull = List.of("armour", "hull");

        assertEquals(plain.of(armourAndHull) * 2f, faction.of(armourAndHull), 0.001f);
        assertEquals(plain.of(armourAndHull) * 6f, factionAndSystem.of(armourAndHull), 0.001f);
    }

    @Test
    void focusOnAParentTagReachesNodesWithItsChildTags() {
        NpcRelevance plain = NpcRelevance.of(BALLISTIC_FRIGATE, Set.of());
        NpcRelevance weaponFocus = NpcRelevance.of(BALLISTIC_FRIGATE, Set.of(), List.of(Map.of("weapon", 2f)));

        assertEquals(plain.of(List.of("ballistic")) * 2f, weaponFocus.of(List.of("ballistic")), 0.001f);
        assertEquals(plain.of(List.of("kinetic")), weaponFocus.of(List.of("kinetic")), 0.001f);
    }

    @Test
    void relevanceFavoursTheShipsOwnShieldType() {
        ShipProfile omniFrigate = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.OMNI).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
        ShipProfile shieldlessFrigate = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.NONE).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
        NpcRelevance front = NpcRelevance.of(BALLISTIC_FRIGATE, Set.of());
        NpcRelevance omni = NpcRelevance.of(omniFrigate, Set.of());
        NpcRelevance shieldless = NpcRelevance.of(shieldlessFrigate, Set.of());

        assertTrue(front.of(List.of("front_shield")) > front.of(List.of("omni_shield")));
        assertTrue(omni.of(List.of("omni_shield")) > omni.of(List.of("front_shield")));
        assertTrue(shieldless.of(List.of("shieldless")) > front.of(List.of("shieldless")));
        assertTrue(shieldless.of(List.of("shieldless")) > shieldless.of(List.of("shield")));
    }

    @Test
    void lightlyArmouredHullsRarelyChaseArmour() {
        ShipProfile lightFrigate = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.ENERGY)).baseArmor(100f)
                .build();
        ShipProfile midFrigate = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.ENERGY)).baseArmor(200f)
                .build();

        assertEquals(NpcRelevance.LIGHT_ARMOUR_WEIGHT, NpcRelevance.of(lightFrigate, Set.of()).of(List.of("armour")), 0.001f);
        assertTrue(NpcRelevance.of(midFrigate, Set.of()).of(List.of("armour")) > NpcRelevance.LIGHT_ARMOUR_WEIGHT);
    }

    @Test
    void relevanceFavoursNodesThatMatchTheShip() {
        NpcRelevance relevance = NpcRelevance.of(BALLISTIC_FRIGATE, Set.of());

        assertTrue(relevance.of(List.of("ballistic")) > relevance.of(List.of("missile")));
        assertTrue(relevance.of(List.of("shield")) > relevance.of(List.of("strikecraft")));
        assertEquals(NpcRelevance.UNTHEMED, relevance.of(List.of("core")));
    }

    @Test
    void aChildTagTakesItsNearestWeightedAncestorsWeight() {
        NpcRelevance relevance = NpcRelevance.of(BALLISTIC_FRIGATE, Set.of());

        assertEquals(relevance.of(List.of("weapon")), relevance.of(List.of("damage")), 0.001f);
        assertEquals(relevance.of(List.of("logistics")), relevance.of(List.of("sensors")), 0.001f);
        assertTrue(relevance.of(List.of("ballistic")) > relevance.of(List.of("weapon")), "a tag with its own weight keeps it");
    }
}
