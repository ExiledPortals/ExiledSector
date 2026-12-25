package exiledsector.skills.skilleffect.scar;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.CollisionGridAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.skills.skilleffect.damage.EngineArcs;
import exiledsector.skills.skilleffect.damage.HitMix;
import exiledsector.skills.skilleffect.weapon.TargetDamageBonusListener;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Random;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScarListenersTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() {
        SettingsAPI settings = game.settings();
        game.dMods("degraded_engines");
        game.hullMod("heavyarmor");
        game.combat().listeners();
    }

    private static ShipAPI ship(String id, int owner, String... hullMods) {
        ShipAPI ship = mock(ShipAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(ship.getId()).thenReturn(id);
        when(ship.getOwner()).thenReturn(owner);
        when(ship.isAlive()).thenReturn(true);
        when(ship.getMutableStats()).thenReturn(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS));
        when(ship.getVariant()).thenReturn(variant);
        when(variant.getHullMods()).thenReturn(List.of(hullMods));
        return ship;
    }

    private static ShipAPI owner(String key, float magnitude) {
        ShipAPI owner = ship("boss", 1);
        when(owner.getMutableStats().getDynamic().getValue(key, 0f)).thenReturn(magnitude);
        return owner;
    }

    private static DamageAPI damage(DamageType type) {
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getModifier()).thenReturn(mock(MutableStat.class));
        when(damage.getType()).thenReturn(type);
        when(damage.getBaseDamage()).thenReturn(100f);
        return damage;
    }

    private static MissileAPI mine() {
        MissileAPI mine = mock(MissileAPI.class);
        when(mine.isMine()).thenReturn(true);
        return mine;
    }

    private static DamagingProjectileAPI shot(String weaponId) {
        DamagingProjectileAPI shot = mock(DamagingProjectileAPI.class);
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getId()).thenReturn(weaponId);
        when(shot.getWeapon()).thenReturn(weapon);
        when(shot.getProjectileSpecId()).thenReturn(weaponId + "_shot");
        return shot;
    }

    @Test
    void mineHitsOnTheOwnerTakeLessDamage() {
        ShipAPI owner = owner(MineDamageTakenListener.REDUCTION_PERCENT_KEY, 25f);
        MineDamageTakenListener listener = new MineDamageTakenListener(owner);
        DamageAPI hit = damage(DamageType.HIGH_EXPLOSIVE);

        String modId = listener.modifyDamageTaken(mine(), owner, hit, new Vector2f(), false);

        assertEquals("exiledSector_scarMineDamageTaken_boss", modId);
        verify(hit.getModifier()).modifyMult(modId, 0.75f);
    }

    @Test
    void ordinaryShotsKeepTheirDamage() {
        ShipAPI owner = owner(MineDamageTakenListener.REDUCTION_PERCENT_KEY, 25f);
        MineDamageTakenListener listener = new MineDamageTakenListener(owner);
        DamageAPI hit = damage(DamageType.HIGH_EXPLOSIVE);

        assertNull(listener.modifyDamageTaken(shot("heavymauler"), owner, hit, new Vector2f(), false));
        verify(hit.getModifier(), never()).modifyMult(anyString(), anyFloat());
    }

    @Test
    void collisionsWhileTouchingSomethingTakeLessDamage() {
        ShipAPI owner = owner(CollisionDamageTakenListener.REDUCTION_PERCENT_KEY, 50f);
        when(owner.getLocation()).thenReturn(new Vector2f());
        when(owner.getCollisionRadius()).thenReturn(100f);
        CombatEntityAPI asteroid = mock(CombatEntityAPI.class);
        when(asteroid.getLocation()).thenReturn(new Vector2f(150f, 0f));
        when(asteroid.getCollisionRadius()).thenReturn(50f);
        when(asteroid.getCollisionClass()).thenReturn(CollisionClass.ASTEROID);
        CollisionGridAPI shipGrid = mock(CollisionGridAPI.class);
        when(shipGrid.getCheckIterator(any(), anyFloat(), anyFloat())).thenAnswer(invocation -> List.<Object>of(asteroid).iterator());
        when(game.engine().getShipGrid()).thenReturn(shipGrid);
        CollisionDamageTakenListener listener = new CollisionDamageTakenListener(owner);
        DamageAPI hit = damage(DamageType.KINETIC);

        String modId = listener.modifyDamageTaken(null, owner, hit, new Vector2f(), false);

        assertEquals("exiledSector_scarCollisionDamageTaken_boss", modId);
        verify(hit.getModifier()).modifyMult(modId, 0.5f);
    }

    @Test
    void collisionReductionIgnoresWeaponHits() {
        ShipAPI owner = owner(CollisionDamageTakenListener.REDUCTION_PERCENT_KEY, 50f);
        CollisionDamageTakenListener listener = new CollisionDamageTakenListener(owner);
        DamageAPI hit = damage(DamageType.KINETIC);

        assertNull(listener.modifyDamageTaken(shot("heavymauler"), owner, hit, new Vector2f(), false));
        verify(hit.getModifier(), never()).modifyMult(anyString(), anyFloat());
    }

    private static ShipAPI captainedBy(String id, boolean player) {
        ShipAPI ship = ship(id, 0);
        PersonAPI captain = mock(PersonAPI.class);
        when(captain.isPlayer()).thenReturn(player);
        when(ship.getCaptain()).thenReturn(captain);
        return ship;
    }

    static Stream<Arguments> targetDamageBonuses() {
        return Stream.of(
                Arguments.of("the player flagship",
                        (Function<Float, TargetDamageBonusListener>) percent -> new PlayerFlagshipDamageListener(
                                owner(PlayerFlagshipDamageListener.DAMAGE_PERCENT_KEY, percent)),
                        (Supplier<ShipAPI>) () -> captainedBy("flagship", true), (Supplier<ShipAPI>) () -> captainedBy("escort", false)),
                Arguments.of("d-modded ships",
                        (Function<Float, TargetDamageBonusListener>) percent -> new DModdedShipDamageListener(
                                owner(DModdedShipDamageListener.DAMAGE_PERCENT_KEY, percent)),
                        (Supplier<ShipAPI>) () -> ship("scarred", 0, "heavyarmor", "degraded_engines"),
                        (Supplier<ShipAPI>) () -> ship("pristine", 0, "heavyarmor")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("targetDamageBonuses")
    void onlyQualifyingTargetsTakeBonusDamage(String targets, Function<Float, TargetDamageBonusListener> listenerWith,
                                              Supplier<ShipAPI> qualifying, Supplier<ShipAPI> notQualifying) {
        TargetDamageBonusListener listener = listenerWith.apply(20f);
        DamageAPI qualifyingHit = damage(DamageType.KINETIC);
        DamageAPI otherHit = damage(DamageType.KINETIC);

        String modId = listener.modifyDamageDealt(null, qualifying.get(), qualifyingHit, new Vector2f(), false);

        verify(qualifyingHit.getModifier()).modifyPercent(modId, 20f);
        assertNull(listener.modifyDamageDealt(null, notQualifying.get(), otherHit, new Vector2f(), false));
        verify(otherHit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
    }

    @Test
    void eachTargetsDModsAreCheckedOnlyOnce() {
        DModdedShipDamageListener listener = new DModdedShipDamageListener(owner(DModdedShipDamageListener.DAMAGE_PERCENT_KEY, 10f));
        ShipAPI scarred = ship("scarred", 0, "heavyarmor", "degraded_engines");
        DamageAPI secondHit = damage(DamageType.KINETIC);

        String modId = listener.modifyDamageDealt(null, scarred, damage(DamageType.KINETIC), new Vector2f(), false);
        listener.modifyDamageDealt(null, scarred, secondHit, new Vector2f(), true);

        verify(secondHit.getModifier()).modifyPercent(modId, 10f);
        verify(scarred.getVariant(), times(1)).getHullMods();
    }

    @Test
    void kineticAndEnergyWeaponHitsOnEnemiesTurnHighExplosive() {
        HighExplosiveConversionListener listener = new HighExplosiveConversionListener(
                owner(HighExplosiveConversionListener.CHANCE_PERCENT_KEY, 100f), new Random(1));
        DamageAPI kinetic = damage(DamageType.KINETIC);
        DamageAPI fragmentation = damage(DamageType.FRAGMENTATION);
        DamageAPI allied = damage(DamageType.ENERGY);

        assertNull(listener.modifyDamageDealt(shot("heavymauler"), ship("enemy", 0), kinetic, new Vector2f(), false));
        listener.modifyDamageDealt(shot("vulcan"), ship("enemy", 0), fragmentation, new Vector2f(), false);
        listener.modifyDamageDealt(shot("pulselaser"), ship("ally", 1), allied, new Vector2f(), false);

        verify(kinetic).setType(DamageType.HIGH_EXPLOSIVE);
        verify(fragmentation, never()).setType(any());
        verify(allied, never()).setType(any());
    }

    @Test
    void noChanceMeansNoConversion() {
        HighExplosiveConversionListener listener = new HighExplosiveConversionListener(
                owner(HighExplosiveConversionListener.CHANCE_PERCENT_KEY, 0f), new Random(1));
        DamageAPI kinetic = damage(DamageType.KINETIC);

        listener.modifyDamageDealt(shot("heavymauler"), ship("enemy", 0), kinetic, new Vector2f(), false);

        verify(kinetic, never()).setType(any());
    }

    @Test
    void theHighExplosiveConversionSharesTheWholeHitWithAPartialConversion() {
        ShipAPI owner = owner(HighExplosiveConversionListener.CHANCE_PERCENT_KEY, 100f);
        HitMix.Resolver partialConversion = hit -> hit.convert(DamageType.ENERGY, DamageType.KINETIC, 0.4f);
        when(owner.hasListenerOfClass(HitMix.Resolver.class)).thenReturn(true);
        when(owner.getListeners(HitMix.Resolver.class)).thenReturn(List.of(partialConversion));
        HighExplosiveConversionListener listener = new HighExplosiveConversionListener(owner, new Random(1));

        HitMix.Hit hit = HitMix.resolve(owner, listener, shot("pulselaser"), ship("enemy", 0), damage(DamageType.ENERGY), new Vector2f(), false);

        assertEquals(1f / 1.4f, hit.shares().share(DamageType.HIGH_EXPLOSIVE), 1e-4f);
        assertEquals(0.4f / 1.4f, hit.shares().share(DamageType.KINETIC), 1e-4f);
        assertEquals(0f, hit.shares().share(DamageType.ENERGY), 1e-4f);
    }

    @Test
    void arcsFromTheOwnersScriptedWeaponsConvertButArcsFromNowhereDoNot() {
        ShipAPI owner = owner(HighExplosiveConversionListener.CHANCE_PERCENT_KEY, 100f);
        WeaponAPI shockRepeater = EngineArcs.scriptedWeapon(mock(WeaponSlotAPI.class), new Vector2f(20f, 0f), new Vector2f(10f, 0f));
        when(owner.getAllWeapons()).thenReturn(List.of(shockRepeater));
        HighExplosiveConversionListener listener = new HighExplosiveConversionListener(owner, new Random(1));
        DamageAPI weaponArc = damage(DamageType.ENERGY);
        DamageAPI strayArc = damage(DamageType.ENERGY);

        listener.modifyDamageDealt(EngineArcs.startingAt(owner, new Vector2f(30f, 0f)), ship("enemy", 0), weaponArc, new Vector2f(), false);
        listener.modifyDamageDealt(EngineArcs.startingAt(owner, new Vector2f(-200f, 0f)), ship("enemy", 0), strayArc, new Vector2f(), false);

        verify(weaponArc).setType(DamageType.HIGH_EXPLOSIVE);
        verify(strayArc, never()).setType(any());
    }
}
