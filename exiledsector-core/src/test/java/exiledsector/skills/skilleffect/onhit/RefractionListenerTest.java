package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.CsvIdList;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;
import exiledsector.skills.skilleffect.weapon.BallisticAsEnergy;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RefractionListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private MockedStatic<WeaponDroneFactory> factory;
    private RefractionDrones drones;
    private ShipAPI ship;
    private RefractionListener listener;

    @BeforeEach
    void setUp() {
        game.combat().listeners();
        factory = Mockito.mockStatic(WeaponDroneFactory.class);
        factory.when(() -> WeaponDroneFactory.supportsProjectile(any())).thenReturn(true);
        ship = firingShip(20f);
        drones = mock(RefractionDrones.class);
        listener = new RefractionListener(ship, drones);
    }

    @AfterEach
    void tearDown() {
        factory.close();
    }

    private static ShipAPI firingShip(float falloffPercent) {
        return TestShip.ship()
                .dynamic(RefractionListener.CHANCE_KEY, 100f)
                .dynamic(RefractionListener.FALLOFF_KEY, falloffPercent)
                .build();
    }

    private static ShipAPI enemy(Vector2f location) {
        ShipAPI enemy = TestShip.ship().enemy().at(location).build();
        when(enemy.getCollisionClass()).thenReturn(CollisionClass.SHIP);
        return enemy;
    }

    private static WeaponAPI weapon(String id, boolean isBeam, WeaponAPI.WeaponType type) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getId()).thenReturn(id);
        when(weapon.isBeam()).thenReturn(isBeam);
        when(weapon.getType()).thenReturn(type);
        when(weapon.getRange()).thenReturn(1000f);
        return weapon;
    }

    private static WeaponAPI energyGun() {
        return weapon("energy_gun", false, WeaponAPI.WeaponType.ENERGY);
    }

    private static DamagingProjectileAPI shot(WeaponAPI weapon, RefractionLink tag) {
        DamagingProjectileAPI projectile = mock(DamagingProjectileAPI.class);
        Map<String, Object> data = new HashMap<>();
        when(projectile.getWeapon()).thenReturn(weapon);
        when(projectile.getCustomData()).thenReturn(data);
        if (tag != null) {
            data.put(RefractionLink.HIT_LIST_KEY, tag.hitSoFar());
            data.put(RefractionLink.COUNT_KEY, tag.chainCount());
            data.put(RefractionLink.DEALT_MULT_KEY, tag.dealtMult());
        }
        return projectile;
    }

    private void stubShips(ShipAPI... ships) {
        game.combat().shipGridOver(List.of(ships));
    }

    private static DamageAPI damage(float base) {
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getDamage()).thenReturn(base);
        when(damage.getBaseDamage()).thenReturn(base);
        return damage;
    }

    private RefractionLink launchedLink(WeaponAPI weapon, ShipAPI hitShip, ShipAPI expectedTarget) {
        ArgumentCaptor<RefractionLink> link = ArgumentCaptor.forClass(RefractionLink.class);
        verify(drones).launch(eq(listener), eq(weapon), eq(hitShip), any(Vector2f.class), eq(expectedTarget), link.capture());
        return link.getValue();
    }

    @Test
    void aShieldHitRefractsTowardsTheNearestEnemyWithTheFirstHopsFalloff() {
        WeaponAPI weapon = energyGun();
        ShipAPI hit = enemy(new Vector2f(0f, 0f));
        ShipAPI near = enemy(new Vector2f(100f, 0f));
        ShipAPI far = enemy(new Vector2f(400f, 0f));
        stubShips(ship, hit, far, near);

        listener.modifyDamageDealt(shot(weapon, null), hit, damage(100f), new Vector2f(), true);

        RefractionLink link = launchedLink(weapon, hit, near);
        assertEquals(1, link.chainCount());
        assertEquals(0.8f, link.dealtMult(), 0.0001f);
        assertEquals(List.of(ship, hit), link.hitSoFar());
    }

    @Test
    void aRefractedShotDealsItsReducedShareAndRefractsOnToTheNearestShipNotAlreadyHit() {
        WeaponAPI weapon = energyGun();
        ShipAPI firstTarget = enemy(new Vector2f(100f, 150f));
        ShipAPI current = enemy(new Vector2f(100f, 0f));
        ShipAPI farther = enemy(new Vector2f(400f, 0f));
        stubShips(ship, firstTarget, current, farther);
        DamageAPI damage = damage(100f);

        listener.modifyDamageDealt(shot(weapon, new RefractionLink(List.of(ship, firstTarget), 1, 0.8f)), current, damage,
                new Vector2f(100f, 0f), true);

        verify(damage).setDamage(80f);
        RefractionLink link = launchedLink(weapon, current, farther);
        assertEquals(2, link.chainCount());
        assertEquals(0.64f, link.dealtMult(), 0.0001f);
        assertEquals(List.of(ship, firstTarget, current), link.hitSoFar());
    }

    @Test
    void aRefractedShotThatHitsHullDealsItsReducedShareWithoutRefracting() {
        ShipAPI current = enemy(new Vector2f(100f, 0f));
        stubShips(ship, current, enemy(new Vector2f(200f, 0f)));
        DamageAPI damage = damage(100f);

        listener.modifyDamageDealt(shot(energyGun(), new RefractionLink(List.of(ship), 1, 0.5f)), current, damage, new Vector2f(), false);

        verify(damage).setDamage(50f);
        verify(drones, never()).launch(any(), any(), any(), any(), any(), any());
    }

    @Test
    void aWeaponsOwnRefractionLineWithTheFalloffNodeOnTheShipFallsOffOnceAndIgnoresAnyFalloffOfItsOwn() {
        WeaponAPI weapon = energyGun();
        WeaponLocalMagnitudes.add(ship, weapon.getId(), RefractionListener.HULL_CHANCE_KEY, 100f);
        WeaponLocalMagnitudes.add(ship, weapon.getId(), RefractionListener.FALLOFF_KEY, 50f);
        ShipAPI hit = enemy(new Vector2f(0f, 0f));
        ShipAPI near = enemy(new Vector2f(100f, 0f));
        stubShips(ship, hit, near);

        listener.modifyDamageDealt(shot(weapon, null), hit, damage(100f), new Vector2f(), false);

        assertEquals(0.8f, launchedLink(weapon, hit, near).dealtMult(), 0.0001f);
    }

    @Test
    void aWeaponsOwnRefractionLineFallsOffByTheNodesShareOnAShipWithoutTheFalloffNode() {
        ShipAPI firingShip = TestShip.ship().build();
        RefractionListener ownListener = new RefractionListener(firingShip, drones);
        WeaponAPI weapon = energyGun();
        WeaponLocalMagnitudes.add(firingShip, weapon.getId(), RefractionListener.CHANCE_KEY, 100f);
        ShipAPI hit = enemy(new Vector2f(0f, 0f));
        ShipAPI near = enemy(new Vector2f(100f, 0f));
        stubShips(firingShip, hit, near);

        ownListener.modifyDamageDealt(shot(weapon, null), hit, damage(100f), new Vector2f(), true);

        ArgumentCaptor<RefractionLink> link = ArgumentCaptor.forClass(RefractionLink.class);
        verify(drones).launch(eq(ownListener), eq(weapon), eq(hit), any(Vector2f.class), eq(near), link.capture());
        assertEquals(1f - OnHitSkillEffect.REFRACTION_FALLOFF_PERCENT / 100f, link.getValue().dealtMult(), 0.0001f);
    }

    @Test
    void aShipWithoutTheFalloffNodeOrAWeaponLineRefractsWithoutFalloff() {
        ShipAPI firingShip = TestShip.ship().dynamic(RefractionListener.CHANCE_KEY, 100f).build();
        RefractionListener ownListener = new RefractionListener(firingShip, drones);
        WeaponAPI weapon = energyGun();
        ShipAPI hit = enemy(new Vector2f(0f, 0f));
        ShipAPI near = enemy(new Vector2f(100f, 0f));
        stubShips(firingShip, hit, near);

        ownListener.modifyDamageDealt(shot(weapon, null), hit, damage(100f), new Vector2f(), true);

        ArgumentCaptor<RefractionLink> link = ArgumentCaptor.forClass(RefractionLink.class);
        verify(drones).launch(eq(ownListener), eq(weapon), eq(hit), any(Vector2f.class), eq(near), link.capture());
        assertEquals(1f, link.getValue().dealtMult(), 0.0001f);
    }

    @Test
    void anArmorOrHullHitRefractsWithTheHullChance() {
        ship.getMutableStats().getDynamic().getMod(RefractionListener.HULL_CHANCE_KEY).modifyFlat("test", 100f);
        WeaponAPI weapon = energyGun();
        ShipAPI hit = enemy(new Vector2f(0f, 0f));
        ShipAPI near = enemy(new Vector2f(100f, 0f));
        stubShips(ship, hit, near);

        listener.modifyDamageDealt(shot(weapon, null), hit, damage(100f), new Vector2f(), false);

        assertEquals(1, launchedLink(weapon, hit, near).chainCount());
    }

    @Test
    void aShotAtTheMaxRefractionCountNeverRefractsAgain() {
        ShipAPI current = enemy(new Vector2f(100f, 0f));
        stubShips(ship, current, enemy(new Vector2f(200f, 0f)));

        listener.modifyDamageDealt(shot(energyGun(), new RefractionLink(List.of(ship), MaxRefractionCountConfig.DEFAULT, 1f)), current,
                damage(100f), new Vector2f(), true);

        verify(drones, never()).launch(any(), any(), any(), any(), any(), any());
    }

    @Test
    void aShotOneRefractionBelowTheCapStillRefracts() {
        WeaponAPI weapon = energyGun();
        ShipAPI current = enemy(new Vector2f(100f, 0f));
        ShipAPI next = enemy(new Vector2f(200f, 0f));
        stubShips(ship, current, next);

        listener.modifyDamageDealt(shot(weapon, new RefractionLink(List.of(ship), MaxRefractionCountConfig.DEFAULT - 1, 1f)), current,
                damage(100f), new Vector2f(100f, 0f), true);

        assertEquals(MaxRefractionCountConfig.DEFAULT, launchedLink(weapon, current, next).chainCount());
    }

    @Test
    void aFriendlyShieldNeverStartsARefractionButARefractedShotStillDealsItsReducedShare() {
        ShipAPI friendly = enemy(new Vector2f(0f, 0f));
        when(friendly.getOwner()).thenReturn(0);
        stubShips(ship, friendly, enemy(new Vector2f(100f, 0f)));
        DamageAPI damage = damage(100f);

        listener.modifyDamageDealt(shot(energyGun(), new RefractionLink(List.of(ship), 1, 0.8f)), friendly, damage, new Vector2f(), true);

        verify(damage).setDamage(80f);
        verify(drones, never()).launch(any(), any(), any(), any(), any(), any());
    }

    @Test
    void beamsAndNonEnergyWeaponsNeverRefractOrLoseDamage() {
        ShipAPI hit = enemy(new Vector2f(0f, 0f));
        stubShips(ship, hit, enemy(new Vector2f(100f, 0f)));
        DamageAPI damage = damage(100f);
        RefractionLink tag = new RefractionLink(List.of(ship), 1, 0.5f);

        listener.modifyDamageDealt(shot(weapon("beam", true, WeaponAPI.WeaponType.ENERGY), tag), hit, damage, new Vector2f(), true);
        listener.modifyDamageDealt(shot(weapon("gun", false, WeaponAPI.WeaponType.BALLISTIC), tag), hit, damage, new Vector2f(), true);

        verify(damage, never()).setDamage(anyFloat());
        verify(drones, never()).launch(any(), any(), any(), any(), any(), any());
    }

    @Test
    void ballisticShotsRefractWhileBallisticCountsAsEnergy() {
        ship.getMutableStats().getDynamic().getMod(BallisticAsEnergy.KEY).modifyFlat("fafnir", 1f);
        WeaponAPI gun = weapon("gun", false, WeaponAPI.WeaponType.BALLISTIC);
        when(gun.getShip()).thenReturn(ship);
        ShipAPI hit = enemy(new Vector2f(0f, 0f));
        ShipAPI near = enemy(new Vector2f(100f, 0f));
        stubShips(ship, hit, near);

        listener.modifyDamageDealt(shot(gun, null), hit, damage(100f), new Vector2f(), true);

        assertEquals(1, launchedLink(gun, hit, near).chainCount());
    }

    @Test
    void blocklistedWeaponsNeverRefract() throws Exception {
        SettingsAPI settings = game.settings();
        org.json.JSONArray rows = new org.json.JSONArray().put(new org.json.JSONObject().put("weapon", "blocklisted_gun"));
        when(settings.getMergedSpreadsheetDataForMod("weapon", "data/config/exiledSector/energy_chain_blocklist.csv", "exiledSector"))
                .thenReturn(rows);
        when(settings.getMergedSpreadsheetDataForMod("plugin", "data/config/exiledSector/split_beam_effect_blocklist.csv", "exiledSector"))
                .thenReturn(new org.json.JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("hullmod", "data/config/exiledSector/drone_marker_hullmods.csv", "exiledSector"))
                .thenReturn(new org.json.JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("weapon", "data/config/exiledSector/ballistic_pierce_blocklist.csv", "exiledSector"))
                .thenReturn(new org.json.JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("hullmod", "data/config/exiledSector/logistics_dmods.csv", "exiledSector"))
                .thenReturn(new org.json.JSONArray());
        CsvIdList.loadAll();
        ShipAPI hit = enemy(new Vector2f(0f, 0f));
        stubShips(ship, hit, enemy(new Vector2f(100f, 0f)));

        listener.modifyDamageDealt(shot(weapon("blocklisted_gun", false, WeaponAPI.WeaponType.ENERGY), null), hit, damage(100f),
                new Vector2f(), true);

        verify(drones, never()).launch(any(), any(), any(), any(), any(), any());
    }

    @Test
    void alliesHulksDronesAndPhasedShipsAreNeverChosen() {
        WeaponAPI weapon = energyGun();
        ShipAPI hit = enemy(new Vector2f(0f, 0f));
        ShipAPI ally = enemy(new Vector2f(10f, 0f));
        when(ally.getOwner()).thenReturn(0);
        ShipAPI hulk = enemy(new Vector2f(20f, 0f));
        when(hulk.isHulk()).thenReturn(true);
        ShipAPI drone = enemy(new Vector2f(30f, 0f));
        when(drone.getCollisionClass()).thenReturn(CollisionClass.NONE);
        ShipAPI valid = enemy(new Vector2f(500f, 0f));
        stubShips(ship, hit, ally, hulk, drone, valid);

        listener.modifyDamageDealt(shot(weapon, null), hit, damage(100f), new Vector2f(), true);

        launchedLink(weapon, hit, valid);
    }

    @Test
    void nothingRefractsOnceTheFiringShipIsGoneButFalloffStillApplies() {
        when(ship.isAlive()).thenReturn(false);
        ShipAPI hit = enemy(new Vector2f(0f, 0f));
        stubShips(ship, hit, enemy(new Vector2f(100f, 0f)));
        DamageAPI damage = damage(100f);

        listener.modifyDamageDealt(shot(energyGun(), new RefractionLink(List.of(ship), 1, 0.8f)), hit, damage, new Vector2f(), true);

        verify(damage).setDamage(80f);
        verify(drones, never()).launch(any(), any(), any(), any(), any(), any());
    }

    @Test
    void weaponsThatCannotGoOnADroneNeverRefract() {
        factory.when(() -> WeaponDroneFactory.supportsProjectile(any())).thenReturn(false);
        ShipAPI hit = enemy(new Vector2f(0f, 0f));
        stubShips(ship, hit, enemy(new Vector2f(100f, 0f)));

        listener.modifyDamageDealt(shot(energyGun(), null), hit, damage(100f), new Vector2f(), true);

        verify(drones, never()).launch(any(), any(), any(), any(), any(), any());
    }
}
