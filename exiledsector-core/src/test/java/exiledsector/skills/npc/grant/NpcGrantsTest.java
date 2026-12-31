package exiledsector.skills.npc.grant;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@RecordedKitMocks
class NpcGrantsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static final NpcGrantOrigin CHART = new NpcGrantOrigin("starCharts", "chartEnemy", "chart.modifier.enemySource");
    private static final NpcGrantOrigin VOLUME = new NpcGrantOrigin("skillTree", "volume", "ui.stats.source.affinity");
    private static final SkillEffect CRITICAL_STRIKE_CHANCE = SkillEffect.byName("CRITICAL_STRIKE_CHANCE_FLAT");

    private static CampaignFleetAPI fleetOf(String... memberIds) {
        TestFleet fleet = TestFleet.fleet();
        for (String memberId : memberIds) {
            fleet.members(TestMember.member(memberId).variant(TestVariant.create()).build());
        }
        return fleet.build();
    }

    @Test
    void grantsTravelThroughFleetMemoryFleetWideAndPerShip() {
        CampaignFleetAPI fleet = fleetOf("first", "second", "third");
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();

        NpcGrants.writer(CHART).fleetNodes(List.of("fleet_node")).fleetEffects(Map.of(CRITICAL_STRIKE_CHANCE, 10f))
                .memberNodes("first", List.of("own_node", "fleet_node")).memberEffects("first", Map.of(CRITICAL_STRIKE_CHANCE, 5f))
                .memberAura("first", "unique_anger").memberElite("second").writeTo(fleet);

        NpcGrantRecord record = NpcGrants.recorded(memory);
        NpcGrantSet chartGrants = record.set(CHART);
        assertEquals(List.of("fleet_node"), chartGrants.fleetWide().nodeIds());
        assertEquals(Map.of(CRITICAL_STRIKE_CHANCE, 10f), chartGrants.fleetWide().effects());
        assertEquals(List.of("own_node", "fleet_node"), chartGrants.memberGrants("first").nodeIds());
        assertEquals(Map.of(CRITICAL_STRIKE_CHANCE, 5f), chartGrants.memberGrants("first").effects());
        assertEquals(List.of("unique_anger"), chartGrants.memberGrants("first").auraHullItemIds());
        assertEquals(List.of("fleet_node", "own_node"), record.nodeIdsFor("first"));
        assertEquals(List.of("fleet_node"), record.nodeIdsFor("third"));
        assertEquals(List.of("fleet_node"), record.fleetNodeIds());
        assertTrue(record.isElite("second"));
        assertFalse(record.isElite("first"));
        assertEquals(memory.getString(NpcGrants.MEMORY_KEY), NpcGrantCodec.encode(NpcGrantCodec.decode(memory.getString(NpcGrants.MEMORY_KEY))));
        assertTrue(memory.getString(NpcGrants.MEMORY_KEY).startsWith("origin=starCharts,chartEnemy;"));
        assertFalse(memory.getString(NpcGrants.MEMORY_KEY).contains("chart.modifier.enemySource"));
    }

    @Test
    void theGrantsOfASwappedShipMoveToItsReplacementInEveryOrigin() {
        CampaignFleetAPI fleet = fleetOf("replacement", "other");
        NpcGrants.writer(CHART).fleetNodes(List.of("chart_node")).memberElite("swapped").memberNodes("other", List.of("other_node")).writeTo(fleet);
        NpcGrants.writer(VOLUME).memberNodes("swapped", List.of("volume_node")).writeTo(fleet);

        NpcGrants.moveMemberGrants(fleet, "swapped", "replacement");

        NpcGrantRecord record = NpcGrants.recorded(fleet.getMemoryWithoutUpdate());
        assertEquals(List.of("chart_node", "volume_node"), record.nodeIdsFor("replacement"));
        assertTrue(record.isElite("replacement"));
        assertFalse(record.isElite("swapped"));
        assertEquals(List.of("chart_node"), record.nodeIdsFor("swapped"));
        assertEquals(List.of("chart_node", "other_node"), record.nodeIdsFor("other"));
    }

    @Test
    void eachOriginKeepsItsOwnGrantsAndRewritingOneLeavesTheOthersAlone() {
        CampaignFleetAPI fleet = fleetOf("first");
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();

        NpcGrants.writer(CHART).fleetNodes(List.of("chart_node")).writeTo(fleet);
        NpcGrants.writer(VOLUME).memberNodes("first", List.of("volume_node")).writeTo(fleet);
        NpcGrants.writer(CHART).fleetNodes(List.of("new_chart_node")).writeTo(fleet);

        NpcGrantRecord record = NpcGrants.recorded(memory);
        assertEquals(List.of("chartEnemy", "volume"), record.sets().stream().map(set -> set.origin().id()).toList());
        assertEquals(List.of("new_chart_node"), record.set(CHART).fleetWide().nodeIds());
        assertEquals(List.of("new_chart_node", "volume_node"), record.nodeIdsFor("first"));

        NpcGrants.writer(CHART).writeTo(fleet);

        assertNull(NpcGrants.recorded(memory).set(CHART));
        assertEquals(List.of("volume_node"), NpcGrants.recorded(memory).nodeIdsFor("first"));

        NpcGrants.writer(VOLUME).writeTo(fleet);

        assertFalse(memory.contains(NpcGrants.MEMORY_KEY));
    }

    @Test
    void writingGrantsInstallsTheSkillTreeHullModOnlyOnShipsThatReceiveThem() {
        ShipVariantAPI grantedVariant = TestVariant.create();
        ShipVariantAPI ungrantedVariant = TestVariant.create();
        FleetMemberAPI granted = TestMember.member("granted").variant(grantedVariant).build();
        FleetMemberAPI ungranted = TestMember.member("ungranted").variant(ungrantedVariant).build();
        CampaignFleetAPI fleet = TestFleet.of(granted, ungranted);

        NpcGrants.writer(VOLUME).memberNodes("granted", List.of("volume_node")).writeTo(fleet);

        verify(grantedVariant).addMod(SkillTreeHullMod.ID);
        verify(ungrantedVariant, never()).addMod(anyString());
    }

    @Test
    void afterInflationOnlyShipsThatReceiveGrantsGetTheSkillTreeHullModBack() {
        ShipVariantAPI grantedVariant = TestVariant.create();
        ShipVariantAPI ungrantedVariant = TestVariant.create();
        FleetMemberAPI granted = TestMember.member("granted").variant(grantedVariant).build();
        FleetMemberAPI ungranted = TestMember.member("ungranted").variant(ungrantedVariant).build();
        CampaignFleetAPI fleet = TestFleet.of(granted, ungranted);
        fleet.getMemoryWithoutUpdate().set(NpcGrants.MEMORY_KEY, "origin=skillTree,volume;node@granted=volume_node");

        new NpcGrantInflationListener().reportFleetInflated(fleet, null);

        verify(grantedVariant).addMod(SkillTreeHullMod.ID);
        verify(ungrantedVariant, never()).addMod(anyString());
    }

    @Test
    void unreadableEntriesAreSkippedAndTheRestStillReads() {
        CampaignFleetAPI fleet = fleetOf("first");
        fleet.getMemoryWithoutUpdate().set(NpcGrants.MEMORY_KEY, "origin=starCharts,chartEnemy;node=chart_node;effect=NOT_AN_EFFECT:3"
                + ";effect=CRITICAL_STRIKE_CHANCE_FLAT:many;mystery=1;aura@first=unique_anger|node=orphan_node|origin=skillTree,volume;elite@second=1");

        NpcGrantRecord record = NpcGrants.recorded(fleet.getMemoryWithoutUpdate());

        assertEquals(List.of("chartEnemy", "volume"), record.sets().stream().map(set -> set.origin().id()).toList());
        assertEquals(List.of("chart_node"), record.set(CHART).fleetWide().nodeIds());
        assertTrue(record.set(CHART).fleetWide().effects().isEmpty());
        assertEquals(List.of("unique_anger"), record.set(CHART).memberGrants("first").auraHullItemIds());
        assertTrue(record.isElite("second"));
        assertFalse(record.fleetNodeIds().contains("orphan_node"));
    }

    @Test
    void grantsWrittenByADomainThatIsNotEnabledDoNotApply() {
        CampaignFleetAPI fleet = fleetOf("first");
        NpcGrants.writer(CHART).fleetNodes(List.of("chart_node")).memberElite("first").writeTo(fleet);
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();

        assertFalse(NpcGrants.recorded(memory).isEmpty());
        assertTrue(NpcGrants.active(memory).isEmpty());
        assertTrue(NpcGrants.fleetNodeIds(memory).isEmpty());
        assertTrue(NpcGrants.nodeIdsFor(memory, "first").isEmpty());
    }
}
