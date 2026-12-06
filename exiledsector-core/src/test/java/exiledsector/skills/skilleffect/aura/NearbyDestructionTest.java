package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.FighterLaunchBayAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.DestructionWatchHarness;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NearbyDestructionTest {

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

    private static void destroy(ShipAPI ship) {
        when(ship.isAlive()).thenReturn(false);
        when(ship.isHulk()).thenReturn(true);
        when(ship.getHitpoints()).thenReturn(0f);
        when(ship.getOwner()).thenReturn(NEUTRAL);
    }

    private static FighterLaunchBayAPI bay(float rate) {
        FighterLaunchBayAPI bay = mock(FighterLaunchBayAPI.class);
        float[] currentRate = {rate};
        when(bay.getCurrRate()).thenAnswer(call -> currentRate[0]);
        doAnswer(call -> {
            currentRate[0] = call.getArgument(0);
            return null;
        }).when(bay).setCurrRate(anyFloat());
        return bay;
    }

    private static ShipAPI carrier(float percent, List<FighterLaunchBayAPI> bays) {
        ShipAPI carrier = ship(0f, PLAYER);
        TestShip.setDynamic(carrier, WreckReclaimListener.RESTORE_PERCENT_KEY, percent);
        when(carrier.hasLaunchBays()).thenReturn(!bays.isEmpty());
        when(carrier.getLaunchBaysCopy()).thenReturn(bays);
        return carrier;
    }

    @Test
    void eachEnemyShipDestroyedInRangeRestoresReplacementRateUpToFull() {
        FighterLaunchBayAPI wornBay = bay(0.5f);
        FighterLaunchBayAPI nearlyFullBay = bay(0.95f);
        ShipAPI carrier = carrier(10f, List.of(wornBay, nearlyFullBay));
        ShipAPI near = ship(WreckReclaimListener.RANGE * 0.5f, ENEMY);
        ShipAPI alsoNear = ship(-WreckReclaimListener.RANGE * 0.8f, ENEMY);
        ShipAPI far = ship(WreckReclaimListener.RANGE * 1.6f, ENEMY);
        ShipAPI ally = ship(300f, PLAYER);
        battleShips.addAll(List.of(carrier, near, alsoNear, far, ally));
        new WreckReclaimListener(carrier);

        destructionWatch.tick();
        List.of(near, alsoNear, far, ally).forEach(NearbyDestructionTest::destroy);
        destructionWatch.tick();

        assertEquals(0.7f, wornBay.getCurrRate(), 0.0001f);
        assertEquals(1f, nearlyFullBay.getCurrRate(), 0.0001f);
    }

    @Test
    void enemyShipsDestroyedInRangeRepairArmorUntilTheDeploymentCap() {
        ShipAPI plated = ship(0f, PLAYER);
        TestShip.setDynamic(plated, WreckPlatingListener.REPAIR_CAP_PERCENT_KEY, 10f);
        float[][] cells = {{0f, 50f}, {100f, 0f}};
        ArmorGridAPI armorGrid = grid(100f, cells);
        when(plated.getArmorGrid()).thenReturn(armorGrid);
        float range = WreckPlatingListener.RANGE;
        List<ShipAPI> enemies = List.of(ship(range * 0.5f, ENEMY), ship(-range * 0.5f, ENEMY), ship(0f, ENEMY), ship(range * 1.5f, ENEMY));
        float repairPerWreck = 100f * WreckPlatingListener.REPAIR_PERCENT_PER_WRECK / 100f;
        battleShips.add(plated);
        battleShips.addAll(enemies);
        new WreckPlatingListener(plated);

        destructionWatch.tick();
        destroy(enemies.get(0));
        destroy(enemies.get(3));
        destructionWatch.tick();
        assertArrayEquals(new float[]{repairPerWreck, 50f + repairPerWreck}, cells[0], 0.001f);
        assertArrayEquals(new float[]{100f, repairPerWreck}, cells[1], 0.001f);

        destroy(enemies.get(1));
        destroy(enemies.get(2));
        destructionWatch.tick();

        float repaired = cells[0][0] + cells[0][1] + cells[1][0] + cells[1][1] - 150f;
        assertEquals(Math.min(400f * 10f / 100f, 3 * 3 * repairPerWreck), repaired, 0.001f);
    }

    private static ShipAPI frenziedShip(float range) {
        return TestShip.ship("raider").owner(PLAYER).dynamic(FrenzyOnNearbyDestructionListener.RANGE_KEY, range).build();
    }

    @Test
    void eachEnemyShipDestroyedInRangeGrantsAPirateFrenzyStack() {
        ShipAPI raider = frenziedShip(1000f);
        ShipAPI near = ship(800f, ENEMY);
        ShipAPI alsoNear = ship(-900f, ENEMY);
        ShipAPI far = ship(1600f, ENEMY);
        ShipAPI ally = ship(300f, PLAYER);
        ShipAPI fighter = ship(200f, ENEMY);
        when(fighter.isFighter()).thenReturn(true);
        battleShips.addAll(List.of(raider, near, alsoNear, far, ally, fighter));
        new FrenzyOnNearbyDestructionListener(raider);

        destructionWatch.tick();
        List.of(near, alsoNear, far, ally, fighter).forEach(NearbyDestructionTest::destroy);
        destructionWatch.tick();

        assertEquals(10f, raider.getMutableStats().getBallisticRoFMult().getPercentStatMod("exiledSector_pirateFrenzy_raider").getValue(), 1e-4f);
    }

    private static ArmorGridAPI grid(float maxArmorInCell, float[][] cells) {
        ArmorGridAPI grid = mock(ArmorGridAPI.class);
        when(grid.getMaxArmorInCell()).thenReturn(maxArmorInCell);
        when(grid.getGrid()).thenReturn(cells);
        when(grid.getArmorValue(anyInt(), anyInt())).thenAnswer(call -> cells[(int) call.getArgument(0)][(int) call.getArgument(1)]);
        doAnswer(call -> {
            cells[(int) call.getArgument(0)][(int) call.getArgument(1)] = call.getArgument(2);
            return null;
        }).when(grid).setArmorValue(anyInt(), anyInt(), anyFloat());
        return grid;
    }
}
