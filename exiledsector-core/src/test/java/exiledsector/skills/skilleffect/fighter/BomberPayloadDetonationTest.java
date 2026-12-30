package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import com.fs.starfarer.api.loading.DamagingExplosionSpec;
import com.fs.starfarer.api.loading.MissileSpecAPI;
import com.fs.starfarer.api.loading.ShotBehaviorSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.testkit.TestGame;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BomberPayloadDetonationTest {

    private static final float FRAME = 0.1f;
    private static final float DETONATION_SECONDS = BomberPayloadDetonation.CHECK_INTERVAL_SECONDS + FRAME;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private CombatEngineAPI engine;
    private ShipAPI carrier;

    private static final class AlwaysRolls extends Random {
        @Override
        public float nextFloat() {
            return 0f;
        }
    }

    @BeforeEach
    void setUp() {
        engine = game.engine();
        when(engine.isEntityInPlay(any())).thenReturn(true);
        carrier = ship(new Vector2f(0f, 0f));
        when(carrier.getCollisionRadius()).thenReturn(200f);
    }

    private ShipAPI withChance(float chancePercent) {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        DynamicStatsAPI dynamic = mock(DynamicStatsAPI.class);
        when(carrier.getMutableStats()).thenReturn(stats);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(dynamic.getValue(BomberPayloadDetonation.CHANCE_PERCENT_KEY, 0f)).thenReturn(chancePercent);
        return carrier;
    }

    private static ShipAPI ship(Vector2f location) {
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getLocation()).thenReturn(location);
        when(ship.getVelocity()).thenReturn(new Vector2f());
        when(ship.getHitpoints()).thenReturn(100f);
        when(ship.getMaxHitpoints()).thenReturn(100f);
        return ship;
    }

    private static WeaponAPI weapon(WeaponAPI.WeaponType type, boolean usesAmmo, int ammo) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getType()).thenReturn(type);
        when(weapon.usesAmmo()).thenReturn(usesAmmo);
        when(weapon.getAmmo()).thenReturn(ammo);
        when(weapon.getId()).thenReturn(type.name().toLowerCase() + "_" + ammo);
        return weapon;
    }

    private static DamageAPI damage(float amount, DamageType type, float emp) {
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getBaseDamage()).thenReturn(amount);
        when(damage.getDamage()).thenReturn(amount);
        when(damage.getType()).thenReturn(type);
        when(damage.getFluxComponent()).thenReturn(emp);
        return damage;
    }

    private static MissileSpecAPI missileSpec(float damage, DamageType type, float visualRadius, DamagingExplosionSpec explosion,
                                              ShotBehaviorSpecAPI behavior) {
        MissileSpecAPI spec = mock(MissileSpecAPI.class);
        DamageAPI specDamage = damage(damage, type, 0f);
        when(spec.getDamage()).thenReturn(specDamage);
        when(spec.getExplosionRadius()).thenReturn(visualRadius);
        when(spec.getExplosionSpec()).thenReturn(explosion);
        when(spec.getBehaviorSpec()).thenReturn(behavior);
        return spec;
    }

    private static ShotBehaviorSpecAPI behavior(String name, JSONObject params) {
        ShotBehaviorSpecAPI behavior = mock(ShotBehaviorSpecAPI.class);
        when(behavior.getBehavorString()).thenReturn(name);
        when(behavior.getParams()).thenReturn(params);
        return behavior;
    }

    private static WeaponAPI armedWith(WeaponAPI.WeaponType type, int ammo, int burstSize, Object projectileSpec) {
        WeaponAPI weapon = weapon(type, true, ammo);
        WeaponSpecAPI spec = mock(WeaponSpecAPI.class);
        when(spec.getBurstSize()).thenReturn(burstSize);
        when(spec.getProjectileSpec()).thenReturn(projectileSpec);
        when(weapon.getSpec()).thenReturn(spec);
        return weapon;
    }

    private static WeaponAPI beam(int ammo, float damagePerSecond, float burstSeconds, float empPerSecond) {
        WeaponAPI weapon = weapon(WeaponAPI.WeaponType.ENERGY, true, ammo);
        BeamWeaponSpecAPI spec = mock(BeamWeaponSpecAPI.class);
        when(spec.getDamagePerSecond()).thenReturn(damagePerSecond);
        when(spec.getBurstDuration()).thenReturn(burstSeconds);
        when(spec.getEMPPerSecond()).thenReturn(empPerSecond);
        when(spec.getDamageType()).thenReturn(DamageType.ENERGY);
        when(weapon.isBeam()).thenReturn(true);
        when(weapon.getSpec()).thenReturn(spec);
        return weapon;
    }

    private ShipAPI bomber(float distanceFromCarrier, WeaponAPI... weapons) {
        ShipAPI bomber = ship(new Vector2f(distanceFromCarrier, 0f));
        FighterWingAPI wing = mock(FighterWingAPI.class);
        when(wing.getRole()).thenReturn(WingRole.BOMBER);
        when(bomber.getWing()).thenReturn(wing);
        when(bomber.getAllWeapons()).thenReturn(List.of(weapons));
        return bomber;
    }

    private static void fly(BomberPayloadDetonation detonation, float seconds) {
        for (float elapsed = 0f; elapsed < seconds - 1e-4f; elapsed += FRAME) {
            detonation.advance(FRAME);
        }
    }

    private void detonate(ShipAPI bomber) {
        fly(new BomberPayloadDetonation(bomber, withChance(100f), new AlwaysRolls()), DETONATION_SECONDS);
    }

    private Map<DamageType, DamagingExplosionSpec> foldedBlasts(ShipAPI bomber, int count) {
        ArgumentCaptor<DamagingExplosionSpec> blasts = ArgumentCaptor.forClass(DamagingExplosionSpec.class);
        verify(engine, times(count)).spawnDamagingExplosion(blasts.capture(), eq(bomber), any());
        return blasts.getAllValues().stream().collect(Collectors.toMap(DamagingExplosionSpec::getDamageType, Function.identity()));
    }

    @Test
    void theBombersOwnDamageBonusesScaleFoldedDamageAndEmpLikeTheEngine() {
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class);
        MutableStat missileDamage = new MutableStat(1f);
        missileDamage.modifyPercent("test", 50f);
        missileDamage.modifyFlat("test", 0.1f);
        when(stats.getMissileWeaponDamageMult()).thenReturn(missileDamage);
        MutableStat beamDamage = new MutableStat(1f);
        beamDamage.modifyMult("test", 2f);
        when(stats.getBeamWeaponDamageMult()).thenReturn(beamDamage);
        MissileSpecAPI cauldron = missileSpec(750f, DamageType.HIGH_EXPLOSIVE, 150f, null, null);
        DamageAPI withEmp = damage(750f, DamageType.HIGH_EXPLOSIVE, 100f);
        when(cauldron.getDamage()).thenReturn(withEmp);
        WeaponAPI harpoon = armedWith(WeaponAPI.WeaponType.MISSILE, 1, 1, cauldron);
        WeaponAPI lance = beam(1, 1000f, 1f, 0f);
        ShipAPI bomber = bomber(2000f, harpoon, lance);
        when(bomber.getMutableStats()).thenReturn(stats);

        detonate(bomber);

        Map<DamageType, DamagingExplosionSpec> blasts = foldedBlasts(bomber, 2);
        assertEquals(750f * 1.6f, blasts.get(DamageType.HIGH_EXPLOSIVE).getMaxDamage(), 1e-2f);
        assertEquals(100f * 1.6f, blasts.get(DamageType.HIGH_EXPLOSIVE).getMaxEMPDamage(), 1e-2f);
        assertEquals(2000f, blasts.get(DamageType.ENERGY).getMaxDamage(), 1e-2f);
    }
}
