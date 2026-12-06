package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.skills.skilleffect.HullLoss;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OverloadHullDamageListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private static final int OWN_SIDE = 0;
    private static final int ENEMY_SIDE = 1;

    private final float[] fluxLevels = {1000f, 400f};
    private FluxTrackerAPI flux;
    private DynamicStatsAPI dynamic;
    private ShipAPI ship;
    private CombatEngineAPI engine;
    private OverloadHullDamageListener listener;

    @BeforeEach
    void setUp() {
        flux = mock(FluxTrackerAPI.class);
        when(flux.getCurrFlux()).thenAnswer(call -> fluxLevels[0]);
        when(flux.getHardFlux()).thenAnswer(call -> fluxLevels[1]);
        doAnswer(call -> {
            fluxLevels[0] = call.getArgument(0);
            return null;
        }).when(flux).setCurrFlux(anyFloat());
        doAnswer(call -> {
            fluxLevels[1] = call.getArgument(0);
            return null;
        }).when(flux).setHardFlux(anyFloat());
        ship = TestShip.ship().owner(OWN_SIDE).dynamic(OverloadHullDamageListener.HULL_DAMAGE_PERCENT_KEY, 10f).fluxTracker(flux)
                .hitpoints(800f, 1000f).build();
        dynamic = ship.getMutableStats().getDynamic();
        engine = game.engine();
        listener = new OverloadHullDamageListener(ship);
    }

    private void advanceOneFrame() {
        listener.advance(0.016f);
    }

    private static ShipAPI shipOnSide(int owner) {
        ShipAPI other = mock(ShipAPI.class);
        when(other.getOwner()).thenReturn(owner);
        return other;
    }

    private void hitBy(Object source) {
        listener.reportDamageApplied(source, ship, mock(ApplyDamageResultAPI.class));
    }

    @Test
    void anOverloadIsStoppedAndCostsAShareOfMaximumHull() {
        when(flux.isOverloaded()).thenReturn(true);

        advanceOneFrame();

        verify(flux).stopOverload();
        assertEquals(700f, ship.getHitpoints(), 0.001f);
    }

    @Test
    void nothingHappensWhileTheShipIsNotOverloaded() {
        advanceOneFrame();

        verify(flux, never()).stopOverload();
        assertEquals(800f, ship.getHitpoints(), 0.001f);
    }

    @Test
    void withoutTheEffectAnOverloadRunsItsCourse() {
        when(flux.isOverloaded()).thenReturn(true);
        dynamic.getMod(OverloadHullDamageListener.HULL_DAMAGE_PERCENT_KEY).modifyFlat("test", 0f);
        dynamic.getMod(OverloadHullDamageListener.HARD_FLUX_DISSIPATION_PERCENT_KEY).modifyFlat("test", 50f);

        advanceOneFrame();

        verify(flux, never()).stopOverload();
        assertEquals(800f, ship.getHitpoints(), 0.001f);
        assertEquals(400f, fluxLevels[1], 0.001f);
    }

    @Test
    void aReplacedOverloadDissipatesAShareOfHardFluxOnly() {
        when(flux.isOverloaded()).thenReturn(true);
        dynamic.getMod(OverloadHullDamageListener.HARD_FLUX_DISSIPATION_PERCENT_KEY).modifyFlat("test", 50f);

        advanceOneFrame();

        assertEquals(200f, fluxLevels[1], 0.001f);
        assertEquals(800f, fluxLevels[0], 0.001f);
    }

    @Test
    void withoutTheDissipationShareFluxIsLeftAlone() {
        when(flux.isOverloaded()).thenReturn(true);

        advanceOneFrame();

        assertEquals(400f, fluxLevels[1], 0.001f);
        assertEquals(1000f, fluxLevels[0], 0.001f);
    }

    @Test
    void anotherOverloadWithinTheReplacedOnesDurationRunsItsCourseForFree() {
        when(flux.isOverloaded()).thenReturn(true);
        when(flux.getOverloadTimeRemaining()).thenReturn(1f);

        advanceOneFrame();
        advanceOneFrame();
        advanceOneFrame();

        verify(flux, times(1)).stopOverload();
        assertEquals(700f, ship.getHitpoints(), 0.001f);
    }

    @Test
    void anOverloadKeptDuringTheLockoutIsNotCutShortWhenTheLockoutEnds() {
        when(flux.isOverloaded()).thenReturn(true);
        when(flux.getOverloadTimeRemaining()).thenReturn(0.02f);

        advanceOneFrame();
        advanceOneFrame();
        advanceOneFrame();
        advanceOneFrame();

        verify(flux, times(1)).stopOverload();
        assertEquals(700f, ship.getHitpoints(), 0.001f);
    }

    @Test
    void anOverloadBegunAfterTheLockoutIsReplacedAgain() {
        when(flux.isOverloaded()).thenReturn(true);
        when(flux.getOverloadTimeRemaining()).thenReturn(0.02f);
        advanceOneFrame();
        when(flux.isOverloaded()).thenReturn(false);
        advanceOneFrame();
        advanceOneFrame();

        when(flux.isOverloaded()).thenReturn(true);
        advanceOneFrame();

        verify(flux, times(2)).stopOverload();
        assertEquals(600f, ship.getHitpoints(), 0.001f);
    }

    private void verifyKillingBlowFrom(ShipAPI source) {
        ship.setHitpoints(50f);
        when(flux.isOverloaded()).thenReturn(true);
        advanceOneFrame();
        verify(engine).applyDamage(same(ship), any(Vector2f.class), anyFloat(), any(DamageType.class), anyFloat(), anyBoolean(), anyBoolean(),
                source == null ? isNull() : same(source));
    }

    @Test
    void anOverloadThatWouldEmptyTheHullEndsInAKillingBlowFromTheLastEnemyToHitIt() {
        ShipAPI firstEnemy = shipOnSide(ENEMY_SIDE);
        ShipAPI lastEnemy = shipOnSide(ENEMY_SIDE);
        hitBy(firstEnemy);
        hitBy(lastEnemy);
        hitBy(shipOnSide(OWN_SIDE));
        ship.setHitpoints(50f);
        when(flux.isOverloaded()).thenReturn(true);

        advanceOneFrame();

        assertEquals(HullLoss.KILLING_BLOW_HULL_LEFT, ship.getHitpoints(), 0.001f);
        verify(engine).applyDamage(same(ship), any(Vector2f.class), anyFloat(), any(DamageType.class), anyFloat(), anyBoolean(), anyBoolean(),
                same(lastEnemy));
    }

    @Test
    void withNoEnemyDamageTheKillingBlowHasNoSource() {
        hitBy(shipOnSide(OWN_SIDE));
        ship.setHitpoints(50f);
        when(flux.isOverloaded()).thenReturn(true);

        advanceOneFrame();

        verify(engine).applyDamage(same(ship), any(Vector2f.class), anyFloat(), any(DamageType.class), anyFloat(), anyBoolean(), anyBoolean(),
                isNull());
    }

    @Test
    void strikeCraftDamageIsCreditedToTheirCarrier() {
        ShipAPI carrier = shipOnSide(ENEMY_SIDE);
        ShipAPI fighter = shipOnSide(ENEMY_SIDE);
        FighterWingAPI wing = mock(FighterWingAPI.class);
        when(fighter.isFighter()).thenReturn(true);
        when(fighter.getWing()).thenReturn(wing);
        when(wing.getSourceShip()).thenReturn(carrier);

        hitBy(fighter);

        verifyKillingBlowFrom(carrier);
    }

    @Test
    void aProjectileHitIsCreditedToTheShipThatFiredIt() {
        ShipAPI shooter = shipOnSide(ENEMY_SIDE);
        DamagingProjectileAPI missile = mock(DamagingProjectileAPI.class);
        when(missile.getSource()).thenReturn(shooter);
        when(ship.getParamAboutToApplyDamage()).thenReturn(missile);

        hitBy(null);

        verifyKillingBlowFrom(shooter);
    }

    @Test
    void damageToAnotherShipIsIgnored() {
        listener.reportDamageApplied(shipOnSide(ENEMY_SIDE), mock(CombatEntityAPI.class), mock(ApplyDamageResultAPI.class));

        verifyKillingBlowFrom(null);
    }
}
