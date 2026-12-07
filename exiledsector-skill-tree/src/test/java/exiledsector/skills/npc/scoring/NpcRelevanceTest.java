package exiledsector.skills.npc.scoring;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcRelevanceTest {

    private static final ShipProfile BALLISTIC_FRIGATE =
            ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();

    private static NpcRelevance relevance(ShipProfile profile) {
        return relevance(profile, List.of());
    }

    private static NpcRelevance relevance(ShipProfile profile, List<Map<String, Float>> focusSources) {
        return NpcRelevance.of(profile, NpcWeaponShare.presenceOf(profile.weaponKinds()), Set.of(), focusSources);
    }

    @Test
    void focusMultipliesTheShipsOwnTagWeights() {
        NpcRelevance plain = relevance(BALLISTIC_FRIGATE);
        NpcRelevance focused = relevance(BALLISTIC_FRIGATE, List.of(Map.of("ballistic", 2f, "strikecraft", 3f)));

        assertEquals(plain.of(List.of("ballistic"), Map.of()) * 2f, focused.of(List.of("ballistic"), Map.of()), 0.001f);
        assertEquals(plain.of(List.of("strikecraft"), Map.of()) * 3f, focused.of(List.of("strikecraft"), Map.of()), 0.001f);
        assertEquals(plain.of(List.of("flux"), Map.of()), focused.of(List.of("flux"), Map.of()), 0.001f);
    }

    @Test
    void eachFocusSourceAppliesItsStrongestMatchAndSourcesMultiply() {
        NpcRelevance plain = relevance(BALLISTIC_FRIGATE);
        NpcRelevance faction = relevance(BALLISTIC_FRIGATE, List.of(Map.of("armour", 2f, "hull", 1.5f)));
        NpcRelevance factionAndSystem = relevance(BALLISTIC_FRIGATE,
                List.of(Map.of("armour", 2f, "hull", 1.5f), Map.of("hull", 3f)));
        List<String> armourAndHull = List.of("armour", "hull");

        assertEquals(plain.of(armourAndHull, Map.of()) * 2f, faction.of(armourAndHull, Map.of()), 0.001f);
        assertEquals(plain.of(armourAndHull, Map.of()) * 6f, factionAndSystem.of(armourAndHull, Map.of()), 0.001f);
    }

    @Test
    void focusOnAParentTagReachesNodesWithItsChildTags() {
        NpcRelevance plain = relevance(BALLISTIC_FRIGATE);
        NpcRelevance weaponFocus = relevance(BALLISTIC_FRIGATE, List.of(Map.of("weapon", 2f)));

        assertEquals(plain.of(List.of("ballistic"), Map.of()) * 2f, weaponFocus.of(List.of("ballistic"), Map.of()), 0.001f);
        assertEquals(plain.of(List.of("kinetic"), Map.of()), weaponFocus.of(List.of("kinetic"), Map.of()), 0.001f);
    }

    @Test
    void relevanceFavoursTheShipsOwnShieldType() {
        ShipProfile omniFrigate = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.OMNI).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
        ShipProfile shieldlessFrigate = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.NONE).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
        NpcRelevance front = relevance(BALLISTIC_FRIGATE);
        NpcRelevance omni = relevance(omniFrigate);
        NpcRelevance shieldless = relevance(shieldlessFrigate);

        assertTrue(front.of(List.of("front_shield"), Map.of()) > front.of(List.of("omni_shield"), Map.of()));
        assertTrue(omni.of(List.of("omni_shield"), Map.of()) > omni.of(List.of("front_shield"), Map.of()));
        assertTrue(shieldless.of(List.of("shieldless"), Map.of()) > front.of(List.of("shieldless"), Map.of()));
        assertTrue(shieldless.of(List.of("shieldless"), Map.of()) > shieldless.of(List.of("shield"), Map.of()));
    }

    @Test
    void lightlyArmouredHullsRarelyChaseArmour() {
        ShipProfile lightFrigate = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.ENERGY)).baseArmor(100f)
                .build();
        ShipProfile midFrigate = ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.ENERGY)).baseArmor(200f)
                .build();

        assertEquals(NpcRelevance.LIGHT_ARMOUR_WEIGHT, relevance(lightFrigate).of(List.of("armour"), Map.of()), 0.001f);
        assertTrue(relevance(midFrigate).of(List.of("armour"), Map.of()) > NpcRelevance.LIGHT_ARMOUR_WEIGHT);
    }

    @Test
    void relevanceFavoursNodesThatMatchTheShip() {
        NpcRelevance relevance = relevance(BALLISTIC_FRIGATE);

        assertTrue(relevance.of(List.of("ballistic"), Map.of()) > relevance.of(List.of("missile"), Map.of()));
        assertTrue(relevance.of(List.of("shield"), Map.of()) > relevance.of(List.of("strikecraft"), Map.of()));
        assertEquals(NpcRelevance.UNTHEMED, relevance.of(List.of("core"), Map.of()));
    }

    @Test
    void aChildTagTakesItsNearestWeightedAncestorsWeight() {
        NpcRelevance relevance = relevance(BALLISTIC_FRIGATE);

        assertEquals(relevance.of(List.of("weapon"), Map.of()), relevance.of(List.of("damage"), Map.of()), 0.001f);
        assertEquals(relevance.of(List.of("logistics"), Map.of()), relevance.of(List.of("sensors"), Map.of()), 0.001f);
        assertTrue(relevance.of(List.of("ballistic"), Map.of()) > relevance.of(List.of("weapon"), Map.of()), "a tag with its own weight keeps it");
    }
}
