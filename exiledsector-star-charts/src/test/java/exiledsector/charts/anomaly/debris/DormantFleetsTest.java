package exiledsector.charts.anomaly.debris;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.RepLevel;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.ai.CampaignFleetAIAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.RepairTrackerAPI;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl.FIDConfig;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.VariantSource;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.anomaly.AnomalyEncounters;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.loot.DropType;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DormantFleetsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private FactoryAPI factory;
    private StarSystemAPI system;

    @BeforeEach
    void setUp() {
        factory = mock(FactoryAPI.class);
        game.global().when(Global::getFactory).thenReturn(factory);
        system = mock(StarSystemAPI.class);
        when(system.createToken(anyFloat(), anyFloat())).thenReturn(mock(SectorEntityToken.class));
    }

    private CampaignFleetAPI dormantFleet() {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        MemoryAPI memory = new Memory();
        memory.set(DormantFleets.DORMANT_KEY, true);
        memory.set(MemFlags.MEMORY_KEY_MAKE_ALLOW_DISENGAGE, true);
        memory.set(MemFlags.MEMORY_KEY_ALLOW_LONG_PURSUIT, true);
        when(fleet.getMemoryWithoutUpdate()).thenReturn(memory);
        when(fleet.hasTag(DormantFleets.FLEET_TAG)).thenReturn(true);
        when(fleet.getLocation()).thenReturn(new Vector2f(100f, 200f));
        when(fleet.getContainingLocation()).thenReturn(system);
        StatBonus detected = new StatBonus();
        when(fleet.getDetectedRangeMod()).thenReturn(detected);
        DormantFleets.hide(fleet);
        return fleet;
    }

    @Test
    void debrisShipsNeverDropTheirCaptainsCoreAndTheFleetCarriesNoCoreDrops() {
        ShipVariantAPI original = mock(ShipVariantAPI.class);
        ShipVariantAPI own = mock(ShipVariantAPI.class);
        when(original.clone()).thenReturn(own);
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        when(member.getVariant()).thenReturn(original);

        assertSame(own, DormantFleets.ownCorelessVariant(member));

        verify(own).addTag(Tags.VARIANT_DO_NOT_DROP_AI_CORE_FROM_CAPTAIN);
        verify(own).setSource(VariantSource.REFIT);
        verify(member).setVariant(own, false, false);
        verify(original, never()).addTag(anyString());
        assertTrue(DormantFleets.WITHHELD_DROPS.contains(DropType.AI_CORE));
    }

    @Test
    void aShipCrewedWithoutACoreGetsNoCaptainButFullReadiness() {
        game.settings();
        FleetMemberAPI sleeper = TestMember.member("sleeper").build();
        RepairTrackerAPI repairTracker = sleeper.getRepairTracker();
        when(repairTracker.getMaxCR()).thenReturn(0.7f);
        List<Float> setReadiness = new ArrayList<>();
        doAnswer(call -> setReadiness.add(call.getArgument(0))).when(repairTracker).setCR(anyFloat());

        DormantFleets.crew(sleeper, false, 3, 0, 0f, new Random(1L));

        assertNull(sleeper.getCaptain());
        assertEquals(List.of(0.7f), setReadiness);
        assertTrue(sleeper.getVariant().hasTag(Tags.VARIANT_DO_NOT_DROP_AI_CORE_FROM_CAPTAIN));
    }

    @Test
    void wakingOneFleetMakesOnlyItHostileWithoutReputationAndKeepsItAtItsField() {
        CampaignFleetAPI attacked = dormantFleet();
        CampaignFleetAPI other = dormantFleet();
        CampaignFleetAIAPI ai = mock(CampaignFleetAIAPI.class);
        when(factory.createFleetAI(attacked)).thenReturn(ai);

        assertTrue(DormantFleets.wake(attacked));

        MemoryAPI memory = attacked.getMemoryWithoutUpdate();
        assertFalse(DormantFleets.isDormant(attacked));
        assertTrue(memory.getBoolean(MemFlags.MEMORY_KEY_MAKE_HOSTILE));
        assertTrue(memory.getBoolean(MemFlags.MEMORY_KEY_NO_REP_IMPACT));
        assertTrue(memory.getBoolean(MemFlags.MEMORY_KEY_IGNORE_PLAYER_COMMS));
        assertFalse(memory.contains(MemFlags.MEMORY_KEY_ALLOW_LONG_PURSUIT));
        assertFalse(hidden(attacked));
        verify(attacked).setAI(ai);
        verify(attacked).addAssignment(eq(FleetAssignment.ORBIT_AGGRESSIVE), any(SectorEntityToken.class), anyFloat());
        verify(system).createToken(100f, 200f);
        assertTrue(DormantFleets.isDormant(other));
        assertTrue(hidden(other));
        verify(other, never()).setAI(any());
        assertFalse(DormantFleets.wake(attacked));
    }

    @Test
    void aRoamingFleetPatrolsItsSystemWhenItWakes() {
        CampaignFleetAPI restless = dormantFleet();
        SectorEntityToken centre = mock(SectorEntityToken.class);
        when(system.getCenter()).thenReturn(centre);
        when(factory.createFleetAI(restless)).thenReturn(mock(CampaignFleetAIAPI.class));

        assertTrue(DormantFleets.wake(restless, true));

        verify(restless).addAssignment(eq(FleetAssignment.PATROL_SYSTEM), eq(centre), anyFloat());
        verify(restless, never()).addAssignment(eq(FleetAssignment.ORBIT_AGGRESSIVE), any(SectorEntityToken.class), anyFloat());
        assertTrue(restless.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_MAKE_HOSTILE));
    }

    private static ChartGenContext withLines(ChartModifier... effects) {
        List<ChartGenContext.AppliedEffect> applied = new ArrayList<>();
        for (ChartModifier effect : effects) {
            applied.add(new ChartGenContext.AppliedEffect(effect, 1f));
        }
        return ChartGenContext.of(applied);
    }

    @Test
    void aFleetCorruptsOnceUnlessASecondCorruptionIsAllowed() {
        CampaignFleetAPI fleet = dormantFleet();
        ChartGenContext doubleDose = withLines(ChartModifier.CHART_ANOMALOUS_DEBRIS_SECOND_CORRUPTION);

        assertEquals(0, DormantFleets.corruptionsOf(fleet));
        assertEquals(1, DormantFleets.corruptionsLeft(fleet, ChartGenContext.none()));
        assertEquals(2, DormantFleets.corruptionsLeft(fleet, doubleDose));
        assertFalse(DormantFleets.corrupt(fleet, ChartGenContext.none(), 2));

        DormantFleets.markCorrupted(fleet, 1);
        assertEquals(1, DormantFleets.corruptionsOf(fleet));
        assertEquals(0, DormantFleets.corruptionsLeft(fleet, ChartGenContext.none()));
        assertEquals(1, DormantFleets.corruptionsLeft(fleet, doubleDose));
        assertFalse(DormantFleets.corrupt(fleet, doubleDose, 2));

        DormantFleets.markCorrupted(fleet, 2);
        assertEquals(2, DormantFleets.corruptionsOf(fleet));
        assertEquals(0, DormantFleets.corruptionsLeft(fleet, doubleDose));
    }

    @Test
    void silentChoirFleetsAreAlreadyCorruptedTwiceAndAnAwakeFleetCannotBeCorrupted() {
        CampaignFleetAPI choir = dormantFleet();
        DormantFleets.markCorrupted(choir, 2);
        CampaignFleetAPI awake = dormantFleet();
        when(factory.createFleetAI(awake)).thenReturn(mock(CampaignFleetAIAPI.class));
        DormantFleets.wake(awake);

        assertEquals(0, DormantFleets.corruptionsLeft(choir, withLines(ChartModifier.CHART_ANOMALOUS_DEBRIS_ALWAYS_TWICE_CORRUPTED)));
        assertEquals(0, DormantFleets.corruptionsLeft(awake, withLines(ChartModifier.CHART_ANOMALOUS_DEBRIS_SECOND_CORRUPTION)));
    }

    @Test
    void aSilentChoirFleetWokenByRestlessSleepersStaysCorruptedTwiceAndPatrolsItsSystem() {
        CampaignFleetAPI choir = dormantFleet();
        DormantFleets.markCorrupted(choir, 2);
        when(system.getCenter()).thenReturn(mock(SectorEntityToken.class));
        when(factory.createFleetAI(choir)).thenReturn(mock(CampaignFleetAIAPI.class));
        DebrisTuning tuning = DebrisTuning.of(withLines(ChartModifier.CHART_ANOMALOUS_DEBRIS_ALWAYS_TWICE_CORRUPTED,
                ChartModifier.CHART_ANOMALOUS_DEBRIS_AWAKE, ChartModifier.CHART_ANOMALOUS_DEBRIS_ROAMING));

        AnomalousDebris.wakeIfRestless(choir, tuning);

        assertFalse(DormantFleets.isDormant(choir));
        assertEquals(2, DormantFleets.corruptionsOf(choir));
        verify(choir).addAssignment(eq(FleetAssignment.PATROL_SYSTEM), any(SectorEntityToken.class), anyFloat());
        verify(choir, never()).addAssignment(eq(FleetAssignment.ORBIT_AGGRESSIVE), any(SectorEntityToken.class), anyFloat());
    }

    @Test
    void withoutRestlessSleepersAFieldsFleetStaysDormant() {
        CampaignFleetAPI sleeper = dormantFleet();

        AnomalousDebris.wakeIfRestless(sleeper, DebrisTuning.of(withLines(ChartModifier.CHART_ANOMALOUS_DEBRIS_ALWAYS_TWICE_CORRUPTED)));

        assertTrue(DormantFleets.isDormant(sleeper));
        verify(sleeper, never()).addAssignment(any(), any(SectorEntityToken.class), anyFloat());
    }

    @Test
    void aFleetCorruptedBeforeTheCountWasStoredCountsAsCorruptedOnce() {
        CampaignFleetAPI legacy = dormantFleet();
        legacy.getMemoryWithoutUpdate().set(DormantFleets.CORRUPTED_KEY, true);

        assertEquals(1, DormantFleets.corruptionsOf(legacy));
    }

    @Test
    void theDormantFactionIsResetToNeutralWithThePlayerAndEveryOtherFaction() {
        FactionAPI dormant = mock(FactionAPI.class);
        when(dormant.getId()).thenReturn(DormantFleets.FACTION_ID);
        FactionAPI pirates = mock(FactionAPI.class);
        when(pirates.getId()).thenReturn("pirates");
        FactionAPI threat = mock(FactionAPI.class);
        when(threat.getId()).thenReturn("threat");

        DormantFleets.dressFaction(dormant, List.of(dormant, pirates, threat));

        verify(dormant).setRelationship("player", RepLevel.NEUTRAL);
        verify(dormant).setRelationship("pirates", RepLevel.NEUTRAL);
        verify(dormant).setRelationship("threat", RepLevel.NEUTRAL);
        verify(dormant, never()).setRelationship(DormantFleets.FACTION_ID, RepLevel.NEUTRAL);
    }

    @Test
    void anEncounterNeverPullsInOtherFleetsOrTouchesReputation() {
        FIDConfig first = AnomalyEncounters.isolated(true, null, null);
        FIDConfig later = AnomalyEncounters.isolated(false, null, null);

        assertTrue(first.straightToEngage);
        assertFalse(later.straightToEngage);
        assertFalse(first.pullInEnemies);
        assertFalse(first.pullInStations);
        assertFalse(first.impactsEnemyReputation);
        assertFalse(first.showWarningDialogWhenNotHostile);
    }

    private static boolean hidden(CampaignFleetAPI fleet) {
        return fleet.getDetectedRangeMod().computeEffective(1f) == 0f;
    }
}
