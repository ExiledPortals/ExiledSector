package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipwideAIFlags;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class WingBurnDriveTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private final ShipSystemAPI burnDrive = mock(ShipSystemAPI.class);
    private final FighterWingAPI wing = mock(FighterWingAPI.class);

    @Test
    void aTridentFacingItsTargetFromAfarLightsTheBurnDrive() {
        ShipAPI trident = tridentAttacking(TestShip.ship().enemy().at(0f, 2000f).build());

        new WingBurnDrive(trident).advance(1f);

        verify(trident).useSystem();
    }

    @Test
    void aTargetOffToTheSideOrAlreadyCloseGetsNoBurn() {
        ShipAPI besideTrident = tridentAttacking(TestShip.ship().enemy().at(1500f, 1500f).build());
        ShipAPI closeTrident = tridentAttacking(TestShip.ship().enemy().at(0f, 800f).build());

        new WingBurnDrive(besideTrident).advance(1f);
        new WingBurnDrive(closeTrident).advance(1f);

        verify(besideTrident, never()).useSystem();
        verify(closeTrident, never()).useSystem();
    }

    @Test
    void theBurnStopsShortOfTheTargetSoTheTorpedoesStillLaunch() {
        ShipAPI trident = tridentAttacking(TestShip.ship().enemy().at(0f, 600f).build());
        when(burnDrive.isActive()).thenReturn(true);

        new WingBurnDrive(trident).advance(1f);

        verify(burnDrive).deactivate();
    }

    @Test
    void aTridentFlyingHomeFromAfarBurnsBackToItsCarrier() {
        ShipAPI carrier = TestShip.ship().at(0f, -1500f).build();
        ShipAPI trident = trident(270f);
        when(wing.isReturning(trident)).thenReturn(true);
        when(wing.getSourceShip()).thenReturn(carrier);

        new WingBurnDrive(trident).advance(1f);

        verify(trident).useSystem();
    }

    private ShipAPI tridentAttacking(ShipAPI target) {
        ShipAPI trident = trident(90f);
        ShipwideAIFlags aiFlags = new ShipwideAIFlags();
        aiFlags.setFlag(AIFlags.TARGET_FOR_SHIP_SYSTEM, 1f, target);
        when(trident.getAIFlags()).thenReturn(aiFlags);
        return trident;
    }

    private ShipAPI trident(float facing) {
        when(burnDrive.canBeActivated()).thenReturn(true);
        ShipAPI trident = TestShip.fighter().at(0f, 0f).facing(facing).system(burnDrive).build();
        when(trident.getWing()).thenReturn(wing);
        return trident;
    }
}
