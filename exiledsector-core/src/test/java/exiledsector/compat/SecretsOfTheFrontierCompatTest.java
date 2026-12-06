package exiledsector.compat;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class SecretsOfTheFrontierCompatTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final List<FleetMemberAPI> members = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(game.playerFleetData().getMembersListCopy()).thenAnswer(invocation -> new ArrayList<>(members));
    }

    private void addMember(boolean sierrasConcord, boolean inert) {
        TestVariant variant = TestVariant.variant();
        if (sierrasConcord) {
            variant.mods(SecretsOfTheFrontierCompat.SIERRAS_CONCORD_HULL_MOD_ID);
        }
        if (inert) {
            variant.tags(SecretsOfTheFrontierCompat.INERT_TAG);
        }
        members.add(TestMember.member().variant(variant.build()).build());
    }

    @Test
    void sierraIsInTheFleetWhileAShipCarriesHerConcordAndIsNotInert() {
        addMember(false, false);
        assertFalse(SecretsOfTheFrontierCompat.playerHasSierra());

        addMember(true, true);
        assertFalse(SecretsOfTheFrontierCompat.playerHasSierra());

        addMember(true, false);
        assertTrue(SecretsOfTheFrontierCompat.playerHasSierra());
    }

    @Test
    void kindredFallsBackUntilSecretsOfTheFrontierNamesThePlayer() {
        assertEquals("captain", SecretsOfTheFrontierCompat.kindred(false, "captain"));

        game.memory().set(SecretsOfTheFrontierCompat.KINDRED_KEY, "starfarer");
        game.memory().set(SecretsOfTheFrontierCompat.CAPITALISED_KINDRED_KEY, "Starfarer");
        assertEquals("starfarer", SecretsOfTheFrontierCompat.kindred(false, "captain"));
        assertEquals("Starfarer", SecretsOfTheFrontierCompat.kindred(true, "Captain"));
    }
}
