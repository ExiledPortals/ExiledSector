package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.DestructionWatchHarness;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

class RetaliatoryRoutinesTest {

    private static final int PLAYER = 0;
    private static final int ENEMY = 1;
    private static final int NEUTRAL = 100;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final List<Object> battleShips = new ArrayList<>();
    private DestructionWatchHarness destructionWatch;

    @BeforeEach
    void setUp() {
        destructionWatch = new DestructionWatchHarness(game.global(), game.engine(), battleShips);
    }

    private static ShipAPI ship(float x, int owner) {
        return TestShip.ship().at(x, 0f).owner(owner).build();
    }

    private static ShipAPI balancedShip(float percentPerStack) {
        return TestShip.ship().owner(PLAYER).dynamic(RetaliatoryRoutinesListener.PERCENT_PER_STACK_KEY, percentPerStack).build();
    }

    private static void destroy(ShipAPI ship) {
        when(ship.isAlive()).thenReturn(false);
        when(ship.isHulk()).thenReturn(true);
        when(ship.getHitpoints()).thenReturn(0f);
        when(ship.getOwner()).thenReturn(NEUTRAL);
    }

    @Test
    void onlyAlliedShipsLostInRangeAddStacksAndTheBonusScalesWithThem() {
        ShipAPI balanced = balancedShip(5f);
        ShipAPI nearAlly = ship(RetaliatoryRoutinesListener.RANGE * 0.5f, PLAYER);
        ShipAPI farAlly = ship(RetaliatoryRoutinesListener.RANGE * 1.1f, PLAYER);
        ShipAPI nearEnemy = ship(400f, ENEMY);
        ShipAPI allyFighter = ship(200f, PLAYER);
        when(allyFighter.isFighter()).thenReturn(true);
        battleShips.addAll(List.of(balanced, nearAlly, farAlly, nearEnemy, allyFighter));
        new RetaliatoryRoutinesListener(balanced);

        destructionWatch.tick();
        List.of(nearAlly, farAlly, nearEnemy, allyFighter).forEach(RetaliatoryRoutinesTest::destroy);
        destructionWatch.tick();

        assertEquals(5f, balanced.getMutableStats().getBallisticWeaponDamageMult().getPercentStatMod("exiledSector_terribleBalance").getValue(), 1e-4f);
        assertEquals(5f, balanced.getMutableStats().getMissileRoFMult().getPercentStatMod("exiledSector_terribleBalance").getValue(), 1e-4f);
    }

    @Test
    void stacksStopAtTheMaximum() {
        ShipAPI balanced = balancedShip(5f);
        List<ShipAPI> allies = new ArrayList<>();
        for (int i = 0; i < RetaliatoryRoutinesListener.MAX_STACKS + 2; i++) {
            allies.add(ship(100f * (i + 1), PLAYER));
        }
        battleShips.add(balanced);
        battleShips.addAll(allies);
        new RetaliatoryRoutinesListener(balanced);

        destructionWatch.tick();
        allies.forEach(RetaliatoryRoutinesTest::destroy);
        destructionWatch.tick();

        assertEquals(5f * RetaliatoryRoutinesListener.MAX_STACKS,
                balanced.getMutableStats().getBallisticWeaponDamageMult().getPercentStatMod("exiledSector_terribleBalance").getValue(), 1e-4f);
    }
}
