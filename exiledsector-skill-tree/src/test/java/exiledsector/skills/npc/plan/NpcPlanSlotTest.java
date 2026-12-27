package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.npc.weapon.NpcSlotArmament;
import exiledsector.skills.npc.weapon.NpcWeaponRule;
import exiledsector.skills.npc.weapon.NpcWeaponRules;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcPlanSlotTest {

    private static final NpcBuildIdentity BALLISTIC_GUNSHIP = NpcBuildIdentity.focusOf(ballisticGuns(3), new NpcHullFrame(false, false, 0, false));
    private static final NpcBuildIdentity BALLISTIC_BATTLECARRIER = NpcBuildIdentity.focusOf(ballisticGuns(2), new NpcHullFrame(true, true, 2, false));
    private static final NpcBuildIdentity PURE_CARRIER = NpcBuildIdentity.focusOf(ballisticGuns(2), new NpcHullFrame(true, false, 2, false));

    @Test
    void aGunshipFocusesOnTheSlotsMainGroupWhateverItsStockGunsAre() {
        NpcSlotBuild beamAnchor = slot(NpcWeaponFamily.BEAM, Set.of(NpcWeaponFamily.MISSILE));

        assertEquals(Set.of(NpcWeaponFamily.BEAM), beamAnchor.focusFamilies(BALLISTIC_GUNSHIP));
        assertEquals(Set.of(NpcWeaponFamily.BEAM, NpcWeaponFamily.STRIKECRAFT), beamAnchor.focusFamilies(BALLISTIC_BATTLECARRIER));
    }

    @Test
    void aCarrierSlotKeepsAGunshipsOwnFocusAndABattlecarrierKeepsItsGunsOnlyWhenTheSlotComplementsThem() {
        NpcSlotBuild carrierWithGuns = slot(NpcWeaponFamily.STRIKECRAFT, Set.of(NpcWeaponFamily.BALLISTIC));
        NpcSlotBuild carrierWithBeams = slot(NpcWeaponFamily.STRIKECRAFT, Set.of(NpcWeaponFamily.BEAM));

        assertEquals(Set.of(NpcWeaponFamily.BALLISTIC), carrierWithGuns.focusFamilies(BALLISTIC_GUNSHIP));
        assertEquals(Set.of(NpcWeaponFamily.STRIKECRAFT, NpcWeaponFamily.BALLISTIC), carrierWithGuns.focusFamilies(BALLISTIC_BATTLECARRIER));
        assertEquals(Set.of(NpcWeaponFamily.STRIKECRAFT), carrierWithBeams.focusFamilies(BALLISTIC_BATTLECARRIER));
        assertEquals(Set.of(NpcWeaponFamily.STRIKECRAFT), carrierWithGuns.focusFamilies(PURE_CARRIER));
    }

    @Test
    void theSlotArmamentMountsTheMainAndComplementGroupsAndKeepsTheAnchorInsideTheRangeBand() {
        NpcSlotArmament armament = slot(NpcWeaponFamily.BEAM, Set.of(NpcWeaponFamily.MISSILE)).armament();

        assertEquals(Set.of(NpcWeaponFamily.BEAM, NpcWeaponFamily.MISSILE), armament.groups());
        assertTrue(armament.admits(NpcWeaponFamily.MISSILE));
        assertFalse(armament.admits(NpcWeaponFamily.BALLISTIC));
        assertEquals(NpcPlanRange.LONG.minAnchor(), armament.minAnchor());
        assertEquals(Set.of(NpcWeaponFamily.BEAM), armament.pressureGroups());
        assertEquals(Set.of(), armament.finisherGroups());
    }

    @Test
    void aSlotsAndItsBuildaroundsTreeFocusAndTheSlotsOfficerSkillsAddToItsShipBuildsAndTheBuildaroundWeaponRulesJoinTheArmament() {
        NpcShipBuild shipBuild = new NpcShipBuild("beam_artillery", new NpcPlanHulls(Set.of(), Set.of(), Set.of()), NpcWeaponFamily.BEAM, Set.of(),
                NpcPlanRange.LONG, null, null, Set.of(), Set.of(), Set.of(), Map.of("beam", 2f), Map.of("gunnery_implants", 1f));
        NpcWeaponRules beamMajority = new NpcWeaponRules(List.of(NpcWeaponRule.parse("beam>=0.5")));
        NpcPlanSlot slot = new NpcPlanSlot("beam_anchor", new NpcPlanShare(0.2f, false, false), List.of(shipBuild),
                Map.of("beam", 1f, "long_range", 1f), Map.of("gunnery_implants", 1f),
                new NpcBuildaround("gaze", List.of(NpcRequiredNode.always("lions_gaze")), List.of(), null, beamMajority, Map.of(), Map.of("long_range", 1f)));
        NpcSlotBuild slotBuild = slot.with(shipBuild);

        assertEquals(Map.of("beam", 3f, "long_range", 2f), slotBuild.treeFocus());
        assertEquals(Map.of("gunnery_implants", 2f), slotBuild.officerSkills());
        assertEquals(beamMajority, slotBuild.armament().weaponRules());
    }

    private static NpcSlotBuild slot(NpcWeaponFamily mainGroup, Set<NpcWeaponFamily> complementGroups) {
        NpcShipBuild shipBuild = NpcTestPlans.shipBuild("build", new NpcPlanHulls(Set.of(), Set.of(), Set.of()), mainGroup, complementGroups,
                NpcPlanRange.LONG);
        return NpcTestPlans.slot("slot", new NpcPlanShare(0.2f, false, false), shipBuild).with(shipBuild);
    }

    private static NpcWeaponShare ballisticGuns(int mediums) {
        List<FittedWeapon> fitted = new ArrayList<>();
        for (int index = 0; index < mediums; index++) {
            fitted.add(new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC));
        }
        return NpcWeaponShare.of(fitted, NpcWeaponShare.WingShares.NONE);
    }
}
