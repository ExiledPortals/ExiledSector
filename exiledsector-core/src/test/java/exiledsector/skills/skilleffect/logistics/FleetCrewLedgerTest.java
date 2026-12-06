package exiledsector.skills.skilleffect.logistics;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class FleetCrewLedgerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        game.combat().inCampaign();
        when(game.cargo().getCrew()).thenReturn(2);
    }

    @Test
    void roundingUpIgnoresFloatingPointNoise() {
        assertEquals(0, FleetCrewLedger.roundUp(0f));
        assertEquals(1, FleetCrewLedger.roundUp(0.2f));
        assertEquals(5, FleetCrewLedger.roundUp(5.00001f));
        assertEquals(6, FleetCrewLedger.roundUp(5.1f));
    }

    @Test
    void withoutAPlayerFleetTheCrewPoolNeverRunsOutEvenAfterSacrificesAndCredits() {
        when(game.sector().getPlayerFleet()).thenReturn(null);
        FleetCrewLedger ledger = FleetCrewLedger.forCurrentCombat();

        ledger.sacrifice();
        ledger.credit(new Object(), 30f);
        ledger.sacrifice();

        assertTrue(ledger.hasCrew());
        assertEquals(new FleetCrewLedger.CrewChange(0, 0), FleetCrewLedger.drain());
    }

    @Test
    void crewFromABattleQuitWithoutSettlingIsDiscardedInsteadOfReachingTheNextSave() {
        FleetCrewLedger ledger = FleetCrewLedger.forCurrentCombat();
        ledger.credit(new Object(), 4f);
        ledger.sacrifice();

        FleetCrewLedger.discardPending();

        assertEquals(new FleetCrewLedger.CrewChange(0, 0), FleetCrewLedger.drain());
    }
}
