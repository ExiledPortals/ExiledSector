package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.CollisionGridAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

abstract class SingleShotDroneFixture {

    static final float FRAME = 0.016f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    final List<DamagingProjectileAPI> projectiles = new ArrayList<>();
    final Vector2f droneLocation = new Vector2f();
    final StatBonus rangeBonus = new StatBonus();
    MockedStatic<WeaponDroneStats> stats;
    CombatEngineAPI engine;
    CollisionGridAPI objectGrid;
    WeaponAPI weapon;
    WeaponSpecAPI weaponSpec;
    ShipAPI droneShip;
    MutableShipStatsAPI droneStats;
    ShipAPI firingShip;

    @BeforeEach
    void setUpDroneShip() {
        engine = game.engine();
        objectGrid = mock(CollisionGridAPI.class);
        when(engine.getAllObjectGrid()).thenReturn(objectGrid);
        when(objectGrid.getCheckIterator(any(), anyFloat(), anyFloat())).thenAnswer(invocation -> new ArrayList<Object>(projectiles).iterator());
        stats = Mockito.mockStatic(WeaponDroneStats.class);

        weapon = mock(WeaponAPI.class);
        weaponSpec = mock(WeaponSpecAPI.class);
        when(weapon.getSpec()).thenReturn(weaponSpec);
        when(weapon.getRange()).thenAnswer(invocation -> rangeBonus.computeEffective(600f));
        when(weapon.getProjectileSpeed()).thenReturn(1000f);
        when(weapon.getCooldown()).thenReturn(WeaponDroneFactory.SINGLE_SHOT_REFIRE_DELAY);

        droneShip = mock(ShipAPI.class);
        droneStats = mock(MutableShipStatsAPI.class);
        when(droneShip.getMutableStats()).thenReturn(droneStats);
        when(droneShip.getAllWeapons()).thenReturn(List.of(weapon));
        when(droneShip.getLocation()).thenReturn(droneLocation);
        when(droneShip.getVelocity()).thenReturn(new Vector2f(30f, 40f));
        when(droneShip.getMouseTarget()).thenReturn(new Vector2f());
        when(engine.isEntityInPlay(droneShip)).thenReturn(true);
        ShipVariantAPI droneVariant = mock(ShipVariantAPI.class);
        when(droneVariant.getHullMods()).thenReturn(new LinkedHashSet<>());
        when(droneShip.getVariant()).thenReturn(droneVariant);

        firingShip = mock(ShipAPI.class);
        when(firingShip.getMutableStats()).thenReturn(mock(MutableShipStatsAPI.class));
        when(firingShip.getVariant()).thenReturn(mock(ShipVariantAPI.class));
    }

    @AfterEach
    void closeStaticMocks() {
        stats.close();
    }

    static DamagingProjectileAPI projectileFrom(WeaponAPI firedBy) {
        DamagingProjectileAPI projectile = mock(DamagingProjectileAPI.class);
        Map<String, Object> data = new HashMap<>();
        when(projectile.getWeapon()).thenReturn(firedBy);
        when(projectile.getCustomData()).thenReturn(data);
        doAnswer(invocation -> data.put(invocation.getArgument(0), invocation.getArgument(1)))
                .when(projectile).setCustomData(any(), any());
        return projectile;
    }
}
