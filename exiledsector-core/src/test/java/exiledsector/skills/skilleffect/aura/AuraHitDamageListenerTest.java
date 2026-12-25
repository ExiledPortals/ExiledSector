package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.damage.HitMix;
import exiledsector.skills.skilleffect.weapon.HelixBeams;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.AdditionalMatchers.gt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.floatThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class AuraHitDamageListenerTest {

    private static final float EPSILON = 1e-4f;

    private static ShipAPI ship(int owner, Map<String, Float> magnitudes) {
        return TestShip.ship().owner(owner).dynamic(magnitudes).build();
    }

    private static WeaponAPI weapon(WeaponAPI.WeaponType type, WeaponAPI.WeaponSize size, float damagePerSecond, float damagePerShot) {
        WeaponAPI weapon = mock(WeaponAPI.class, RETURNS_DEEP_STUBS);
        when(weapon.getType()).thenReturn(type);
        when(weapon.getSize()).thenReturn(size);
        when(weapon.getSpec().getDerivedStats().getDps()).thenReturn(damagePerSecond);
        when(weapon.getSpec().getDerivedStats().getDamagePerShot()).thenReturn(damagePerShot);
        return weapon;
    }

    private static HitMix.Hit hitBy(Object param, ShipAPI target) {
        HitMix.Hit hit = mock(HitMix.Hit.class);
        when(hit.param()).thenReturn(param);
        when(hit.target()).thenReturn(target);
        return hit;
    }

    private static DamagingProjectileAPI shotFrom(WeaponAPI weapon) {
        DamagingProjectileAPI shot = mock(DamagingProjectileAPI.class);
        when(shot.getWeapon()).thenReturn(weapon);
        return shot;
    }

    private static Random rolling(float roll) {
        return new Random() {
            @Override
            public float nextFloat() {
                return roll;
            }
        };
    }

    @Test
    void eachShotAddsItsShareOfTheDamagePerSecondByFireRateWhateverTheWeaponSize() {
        ShipAPI ally = ship(0, Map.of(AuraHitDamageListener.ADDED_HIGH_EXPLOSIVE_KEY, 20f));
        HitMix.Hit hit = hitBy(shotFrom(weapon(WeaponAPI.WeaponType.BALLISTIC, WeaponAPI.WeaponSize.LARGE, 100f, 50f)), ship(1, Map.of()));

        new AuraHitDamageListener(ally).resolve(hit);

        verify(hit).addDamage(DamageType.HIGH_EXPLOSIVE, 10f);
    }

    @Test
    void aSlowWeaponAddsAtMostTwoSecondsWorthToOneShot() {
        ShipAPI ally = ship(0, Map.of(AuraHitDamageListener.ADDED_HIGH_EXPLOSIVE_KEY, 20f));
        HitMix.Hit hit = hitBy(shotFrom(weapon(WeaponAPI.WeaponType.ENERGY, WeaponAPI.WeaponSize.MEDIUM, 10f, 100f)), ship(1, Map.of()));

        new AuraHitDamageListener(ally).resolve(hit);

        verify(hit).addDamage(DamageType.HIGH_EXPLOSIVE, 20f * AuraHitDamageListener.MAX_SECONDS_PER_SHOT);
    }

    @Test
    void beamsAddTheDamagePerSecondToTheirOwn() {
        ShipAPI ally = ship(0, Map.of(AuraHitDamageListener.ADDED_HIGH_EXPLOSIVE_KEY, 20f));
        WeaponAPI beamWeapon = weapon(WeaponAPI.WeaponType.ENERGY, WeaponAPI.WeaponSize.MEDIUM, 300f, 300f);
        BeamAPI beam = mock(BeamAPI.class);
        when(beam.getWeapon()).thenReturn(beamWeapon);
        HitMix.Hit hit = hitBy(beam, ship(1, Map.of()));

        new AuraHitDamageListener(ally).resolve(hit);

        verify(hit).addDamage(DamageType.HIGH_EXPLOSIVE, 20f);
    }

    @Test
    void eachBeamOfASplitChamberHelixAddsHalfTheDamagePerSecond() {
        ShipAPI ally = ship(0, Map.of(AuraHitDamageListener.ADDED_HIGH_EXPLOSIVE_KEY, 20f));
        WeaponAPI beamWeapon = weapon(WeaponAPI.WeaponType.ENERGY, WeaponAPI.WeaponSize.MEDIUM, 300f, 300f);
        BeamAPI strand = mock(BeamAPI.class);
        when(strand.getWeapon()).thenReturn(beamWeapon);
        HitMix.Hit hit = hitBy(strand, ship(1, Map.of()));

        try (MockedStatic<HelixBeams> helix = Mockito.mockStatic(HelixBeams.class)) {
            helix.when(() -> HelixBeams.strandOf(strand)).thenReturn(new HelixBeams.Strand(1, 0.5f));
            new AuraHitDamageListener(ally).resolve(hit);
        }

        verify(hit).addDamage(DamageType.HIGH_EXPLOSIVE, 10f);
    }

    @Test
    void aShipTheAuraHasLeftSkipsTheHitMixingUntilItReturns() {
        ShipAPI ally = ship(0, Map.of());
        ShipAPI enemy = ship(1, Map.of());
        DamageAPI damage = mock(DamageAPI.class);
        AuraHitDamageListener listener = new AuraHitDamageListener(ally);

        try (MockedStatic<HitMix> mixing = Mockito.mockStatic(HitMix.class)) {
            listener.modifyDamageDealt(null, enemy, damage, null, false);
            mixing.verifyNoInteractions();

            AuraHitDamageListener.grant(ally, AuraHitDamageListener.EXTRA_FRAGMENTATION_PERCENT_KEY, "hatred", 20f);
            listener.modifyDamageDealt(null, enemy, damage, null, false);
            mixing.verify(() -> HitMix.resolve(ally, listener, null, enemy, damage, null, false));
        }
    }

    @Test
    void kineticDamageIsRolledBetweenItsLowAndHighEndOnEveryHit() {
        ShipAPI ally = ship(0, Map.of(AuraHitDamageListener.ADDED_KINETIC_KEY, 30f));
        WeaponAPI smallGun = weapon(WeaponAPI.WeaponType.BALLISTIC, WeaponAPI.WeaponSize.SMALL, 100f, 100f);
        HitMix.Hit lowHit = hitBy(shotFrom(smallGun), ship(1, Map.of()));
        HitMix.Hit highHit = hitBy(shotFrom(smallGun), ship(1, Map.of()));

        new AuraHitDamageListener(ally, rolling(0f)).resolve(lowHit);
        new AuraHitDamageListener(ally, rolling(1f)).resolve(highHit);

        verify(lowHit).addDamage(eq(DamageType.KINETIC), floatNear(AuraHitDamageListener.KINETIC_LOW_PER_SECOND));
        verify(highHit).addDamage(eq(DamageType.KINETIC), floatNear(30f));
    }

    @Test
    void missilesGainExtraFragmentationButNoAddedDamage() {
        ShipAPI ally = ship(0, Map.of(AuraHitDamageListener.ADDED_HIGH_EXPLOSIVE_KEY, 20f, AuraHitDamageListener.EXTRA_FRAGMENTATION_PERCENT_KEY, 15f));
        WeaponAPI launcher = weapon(WeaponAPI.WeaponType.MISSILE, WeaponAPI.WeaponSize.SMALL, 100f, 100f);
        MissileAPI missile = mock(MissileAPI.class);
        when(missile.getWeapon()).thenReturn(launcher);
        HitMix.Hit hit = hitBy(missile, ship(1, Map.of()));

        new AuraHitDamageListener(ally).resolve(hit);

        verify(hit).gainDamage(eq(DamageType.FRAGMENTATION), floatNear(0.15f));
        verify(hit, never()).addDamage(eq(DamageType.HIGH_EXPLOSIVE), gt(0f));
    }

    @Test
    void hitsOnFriendlyShipsGainNothing() {
        ShipAPI ally = ship(0, Map.of(AuraHitDamageListener.ADDED_HIGH_EXPLOSIVE_KEY, 20f, AuraHitDamageListener.EXTRA_FRAGMENTATION_PERCENT_KEY, 15f));
        HitMix.Hit hit = hitBy(shotFrom(weapon(WeaponAPI.WeaponType.BALLISTIC, WeaponAPI.WeaponSize.SMALL, 100f, 100f)), ship(0, Map.of()));

        new AuraHitDamageListener(ally).resolve(hit);

        verify(hit, never()).addDamage(eq(DamageType.HIGH_EXPLOSIVE), anyFloat());
        verify(hit, never()).gainDamage(eq(DamageType.FRAGMENTATION), anyFloat());
    }

    @Test
    void grantingStoresTheValueAndAddsTheListenerOnce() {
        ShipAPI fighter = ship(0, Map.of());
        when(fighter.isFighter()).thenReturn(true);

        AuraHitDamageListener.grant(fighter, AuraHitDamageListener.ADDED_KINETIC_KEY, "source", 45f);

        assertEquals(45f, fighter.getMutableStats().getDynamic().getMod(AuraHitDamageListener.ADDED_KINETIC_KEY).getFlatBonus("source").getValue(), EPSILON);
        verify(fighter).addListener(any(AuraHitDamageListener.class));
    }

    private static float floatNear(float expected) {
        return floatThat(actual -> Math.abs(actual - expected) < EPSILON);
    }
}
