package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.characters.FullName;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.characters.PersonalityAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import com.fs.starfarer.api.loading.MissileSpecAPI;
import com.fs.starfarer.api.loading.ProjectileSpecAPI;
import com.fs.starfarer.api.loading.ProjectileWeaponSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.skilleffect.CsvIdList;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class WeaponDroneFactoryTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();
    private MockedStatic<WeaponDroneStats> stats;
    private SettingsAPI settings;
    private CombatEngineAPI engine;
    private ProjectileWeaponSpecAPI shared;
    private ShipVariantAPI droneVariant;
    private final float[] chargeTime = {0.5f};
    private final int[] burstSize = {3};
    private final float[] refireDelay = {0f};
    private final List<String> seenDuringConstruction = new ArrayList<>();

    @BeforeEach
    void setUp() {
        settings = mock(SettingsAPI.class);
        engine = game.engine();
        game.global().when(Global::getSettings).thenReturn(settings);
        FactoryAPI factory = mock(FactoryAPI.class);
        when(factory.createPerson()).thenReturn(mock(PersonAPI.class, Answers.RETURNS_DEEP_STUBS));
        game.global().when(Global::getFactory).thenReturn(factory);
        stats = Mockito.mockStatic(WeaponDroneStats.class);

        ShipHullSpecAPI hull = mock(ShipHullSpecAPI.class);
        when(settings.getHullSpec(WeaponDroneFactory.hullId())).thenReturn(hull);
        droneVariant = mock(ShipVariantAPI.class);
        when(settings.createEmptyVariant(WeaponDroneFactory.hullId(), hull)).thenReturn(droneVariant);
        shared = mock(ProjectileWeaponSpecAPI.class);
        when(shared.getChargeTime()).thenAnswer(invocation -> chargeTime[0]);
        when(shared.getBurstSize()).thenAnswer(invocation -> burstSize[0]);
        when(shared.getRefireDelay()).thenAnswer(invocation -> refireDelay[0]);
        doAnswer(invocation -> chargeTime[0] = invocation.getArgument(0)).when(shared).setChargeTime(anyFloat());
        doAnswer(invocation -> burstSize[0] = invocation.getArgument(0)).when(shared).setBurstSize(anyInt());
        doAnswer(invocation -> refireDelay[0] = invocation.getArgument(0)).when(shared).setRefireDelay(anyFloat());
        when(shared.getWeaponId()).thenReturn("pulselaser");
        when(settings.getWeaponSpec("pulselaser")).thenReturn(shared);
    }

    @AfterEach
    void tearDown() {
        stats.close();
    }

    private static WeaponAPI weaponWith(Object spec, WeaponAPI.WeaponSize size) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getSpec()).thenReturn((WeaponSpecAPI) spec);
        when(weapon.getSize()).thenReturn(size);
        return weapon;
    }

    private String sharedState() {
        return chargeTime[0] + "/" + burstSize[0] + "/" + refireDelay[0];
    }

    private ShipAPI droneThatRecordsTheSharedSpec() {
        ShipAPI drone = mock(ShipAPI.class, Answers.RETURNS_DEEP_STUBS);
        WeaponAPI droneWeapon = mock(WeaponAPI.class);
        doAnswer(invocation -> seenDuringConstruction.add("clone " + sharedState())).when(droneWeapon).ensureClonedSpec();
        when(drone.getAllWeapons()).thenReturn(List.of(droneWeapon));
        when(engine.createFXDrone(any())).thenAnswer(invocation -> {
            seenDuringConstruction.add("build " + sharedState());
            return drone;
        });
        return drone;
    }

    @Test
    void theDronesWeaponIsBuiltAndClonedAsAnInstantSingleShotThenTheSharedSpecIsRestored() {
        ShipAPI drone = droneThatRecordsTheSharedSpec();
        Object controller = new Object();

        Object result = WeaponDroneFactory.createSingleShot(mock(ShipAPI.class), weaponWith(shared, WeaponAPI.WeaponSize.SMALL),
                built -> controller);

        assertEquals(List.of("build 0.0/1/60.0", "clone 0.0/1/60.0"), seenDuringConstruction);
        assertEquals("0.5/3/0.0", sharedState());
        assertSame(controller, result);
        InOrder order = Mockito.inOrder(drone, engine);
        order.verify(drone).addListener(controller);
        order.verify(engine).addEntity(drone);
    }

    @Test
    void dronesAreBuiltWithVastBulkSoTargetingScriptsThatSkipStationsIgnoreThem() {
        droneThatRecordsTheSharedSpec();

        WeaponDroneFactory.createSingleShot(mock(ShipAPI.class), weaponWith(shared, WeaponAPI.WeaponSize.SMALL), built -> new Object());

        InOrder order = Mockito.inOrder(droneVariant, engine);
        order.verify(droneVariant).addMod(HullMods.VASTBULK);
        order.verify(engine).createFXDrone(droneVariant);
    }

    @Test
    void theSharedSpecIsRestoredEvenWhenBuildingTheDroneFails() {
        when(engine.createFXDrone(any())).thenThrow(new IllegalStateException("bad variant"));

        assertThrows(IllegalStateException.class, () -> WeaponDroneFactory.createSingleShot(mock(ShipAPI.class),
                weaponWith(shared, WeaponAPI.WeaponSize.SMALL), built -> new Object()));

        assertEquals("0.5/3/0.0", sharedState());
    }

    @Test
    void onlyProjectileWeaponsThatFireRealProjectilesCanRefract() {
        ProjectileWeaponSpecAPI projectileGun = mock(ProjectileWeaponSpecAPI.class);
        when(projectileGun.getWeaponId()).thenReturn("support_test_projectile");
        when(projectileGun.getProjectileSpec()).thenReturn(mock(ProjectileSpecAPI.class));
        ProjectileWeaponSpecAPI missileLauncher = mock(ProjectileWeaponSpecAPI.class);
        when(missileLauncher.getWeaponId()).thenReturn("support_test_missile");
        when(missileLauncher.getProjectileSpec()).thenReturn(mock(MissileSpecAPI.class));
        BeamWeaponSpecAPI beam = mock(BeamWeaponSpecAPI.class);
        when(beam.getWeaponId()).thenReturn("support_test_beam");

        assertTrue(WeaponDroneFactory.supportsProjectile(weaponWith(projectileGun, WeaponAPI.WeaponSize.MEDIUM)));
        assertFalse(WeaponDroneFactory.supportsProjectile(weaponWith(missileLauncher, WeaponAPI.WeaponSize.MEDIUM)));
        assertFalse(WeaponDroneFactory.supportsProjectile(weaponWith(beam, WeaponAPI.WeaponSize.MEDIUM)));
    }

    @Test
    void aWeaponMarkedUnsupportedStaysUnsupported() {
        ProjectileWeaponSpecAPI gun = mock(ProjectileWeaponSpecAPI.class);
        when(gun.getWeaponId()).thenReturn("support_test_marked");
        when(gun.getProjectileSpec()).thenReturn(mock(ProjectileSpecAPI.class));
        WeaponAPI weapon = weaponWith(gun, WeaponAPI.WeaponSize.SMALL);

        WeaponDroneFactory.markProjectileUnsupported(weapon);

        assertFalse(WeaponDroneFactory.supportsProjectile(weapon));
    }

    @Test
    void dronesCopyOnlyTheListedMarkerHullModsTheFiringShipHasWithoutDuplicates() throws Exception {
        when(settings.getMergedSpreadsheetDataForMod("hullmod", "data/config/exiledSector/drone_marker_hullmods.csv", "exiledSector"))
                .thenReturn(new org.json.JSONArray().put(new org.json.JSONObject().put("hullmod", "ix_dawnstar_neutron"))
                        .put(new org.json.JSONObject().put("hullmod", "ix_feedback_error")));
        when(settings.getMergedSpreadsheetDataForMod("weapon", "data/config/exiledSector/energy_chain_blocklist.csv", "exiledSector"))
                .thenReturn(new org.json.JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("plugin", "data/config/exiledSector/split_beam_effect_blocklist.csv", "exiledSector"))
                .thenReturn(new org.json.JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("weapon", "data/config/exiledSector/ballistic_pierce_blocklist.csv", "exiledSector"))
                .thenReturn(new org.json.JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("hullmod", "data/config/exiledSector/logistics_dmods.csv", "exiledSector"))
                .thenReturn(new org.json.JSONArray());
        CsvIdList.loadAll();
        ShipAPI firingShip = mock(ShipAPI.class);
        ShipVariantAPI firingVariant = mock(ShipVariantAPI.class);
        when(firingShip.getVariant()).thenReturn(firingVariant);
        when(firingVariant.getHullMods()).thenReturn(List.of("ix_dawnstar_neutron", "exiledSector_core", "safetyoverrides"));
        ShipAPI drone = mock(ShipAPI.class);
        ShipVariantAPI droneVariant = mock(ShipVariantAPI.class);
        java.util.Set<String> droneMods = new java.util.LinkedHashSet<>();
        when(drone.getVariant()).thenReturn(droneVariant);
        when(droneVariant.getHullMods()).thenReturn(droneMods);

        WeaponDroneFactory.mirrorMarkerHullMods(firingShip, drone);
        WeaponDroneFactory.mirrorMarkerHullMods(firingShip, drone);

        assertEquals(java.util.Set.of("ix_dawnstar_neutron"), droneMods);
    }

    @Test
    void aSplitBeamDronesShareListenerRunsBeforeTheSharedListenersSoTheySeeTheSharedDamage() {
        ShipAPI drone = droneThatRecordsTheSharedSpec();
        ShipAPI firingShip = mock(ShipAPI.class);
        DamageDealtModifier sharedListener = mock(DamageDealtModifier.class);
        when(firingShip.getListeners(DamageDealtModifier.class)).thenReturn(List.of(sharedListener));
        DamageDealtModifier share = mock(DamageDealtModifier.class);

        WeaponDroneFactory.create(firingShip, weaponWith(shared, WeaponAPI.WeaponSize.SMALL), share);

        InOrder order = Mockito.inOrder(drone, engine);
        order.verify(drone).addListener(share);
        order.verify(drone).addListener(sharedListener);
        order.verify(engine).addEntity(drone);
    }

    @Test
    void theRefractionControllerIsAddedBeforeTheFiringShipsSharedListeners() {
        ShipAPI drone = droneThatRecordsTheSharedSpec();
        ShipAPI firingShip = mock(ShipAPI.class);
        DamageDealtModifier sharedListener = mock(DamageDealtModifier.class);
        when(firingShip.getListeners(DamageDealtModifier.class)).thenReturn(List.of(sharedListener));
        Object controller = new Object();

        WeaponDroneFactory.createSingleShot(firingShip, weaponWith(shared, WeaponAPI.WeaponSize.SMALL), built -> controller);

        InOrder order = Mockito.inOrder(drone);
        order.verify(drone).addListener(controller);
        order.verify(drone).addListener(sharedListener);
        verify(engine).addEntity(drone);
    }

    @Test
    void officerCopyCarriesTheCaptainsIdentityPersonalityAndEverySkillLevel() {
        PersonAPI captain = mock(PersonAPI.class, Answers.RETURNS_DEEP_STUBS);
        FullName name = mock(FullName.class);
        PersonalityAPI personality = mock(PersonalityAPI.class);
        MutableCharacterStatsAPI.SkillLevelAPI skill = mock(MutableCharacterStatsAPI.SkillLevelAPI.class);
        SkillSpecAPI skillSpec = mock(SkillSpecAPI.class);
        when(captain.getName()).thenReturn(name);
        when(captain.getPortraitSprite()).thenReturn("portrait.png");
        when(captain.getPersonalityAPI()).thenReturn(personality);
        when(personality.getId()).thenReturn("aggressive");
        when(captain.getStats().getLevel()).thenReturn(5);
        when(captain.getStats().getSkillsCopy()).thenReturn(List.of(skill));
        when(skill.getSkill()).thenReturn(skillSpec);
        when(skillSpec.getId()).thenReturn("energy_weapon_mastery");
        when(skill.getLevel()).thenReturn(2f);
        FactoryAPI factory = mock(FactoryAPI.class);
        PersonAPI copy = mock(PersonAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(factory.createPerson()).thenReturn(copy);

        game.global().when(Global::getFactory).thenReturn(factory);

        WeaponDroneFactory.officerCopy(captain, skillId -> true);

        verify(copy).setName(name);
        verify(copy).setPortraitSprite("portrait.png");
        verify(copy).setPersonality("aggressive");
        verify(copy.getStats()).setLevel(5);
        verify(copy.getStats()).setSkillLevel("energy_weapon_mastery", 2f);
    }

    @Test
    void aCaptainSkillThatFailsOnADroneIsLeftOutAndTheOtherSkillsKept() {
        PersonAPI captain = mock(PersonAPI.class, Answers.RETURNS_DEEP_STUBS);
        when(captain.getPersonalityAPI()).thenReturn(mock(PersonalityAPI.class));
        List<MutableCharacterStatsAPI.SkillLevelAPI> skills = new ArrayList<>();
        for (String skillId : List.of("gunnery_implants", "drone_test_fulldive_officer")) {
            MutableCharacterStatsAPI.SkillLevelAPI skill = mock(MutableCharacterStatsAPI.SkillLevelAPI.class);
            SkillSpecAPI skillSpec = mock(SkillSpecAPI.class);
            when(skillSpec.getId()).thenReturn(skillId);
            when(skill.getSkill()).thenReturn(skillSpec);
            when(skill.getLevel()).thenReturn(1f);
            skills.add(skill);
        }
        when(captain.getStats().getSkillsCopy()).thenReturn(skills);
        Map<PersonAPI, Set<String>> skillsByCopy = new HashMap<>();
        FactoryAPI factory = mock(FactoryAPI.class);
        when(factory.createPerson()).thenAnswer(invocation -> {
            PersonAPI copy = mock(PersonAPI.class, Answers.RETURNS_DEEP_STUBS);
            Set<String> copiedSkills = new HashSet<>();
            skillsByCopy.put(copy, copiedSkills);
            MutableCharacterStatsAPI copyStats = copy.getStats();
            Mockito.doAnswer(set -> copiedSkills.add(set.getArgument(0))).when(copyStats).setSkillLevel(Mockito.anyString(), Mockito.anyFloat());
            return copy;
        });
        ShipAPI drone = mock(ShipAPI.class);
        List<PersonAPI> captainsSet = new ArrayList<>();
        Mockito.doAnswer(set -> {
            PersonAPI officer = set.getArgument(0);
            if (skillsByCopy.get(officer).contains("drone_test_fulldive_officer")) {
                throw new NullPointerException("member is null");
            }
            captainsSet.add(officer);
            return null;
        }).when(drone).setCaptain(Mockito.any());

        game.global().when(Global::getFactory).thenReturn(factory);

        WeaponDroneFactory.assignCaptain(drone, captain);
        WeaponDroneFactory.assignCaptain(drone, captain);

        assertEquals(Set.of("gunnery_implants"), skillsByCopy.get(captainsSet.get(captainsSet.size() - 1)));
        assertEquals(Set.of("gunnery_implants"), skillsByCopy.get(captainsSet.get(captainsSet.size() - 2)));
    }

    @Test
    void sharesTickingDamageListenersThroughAPassThroughSoTheyStillTickOnlyOnTheFiringShip() {
        ShipAPI firingShip = mock(ShipAPI.class);
        ShipAPI drone = mock(ShipAPI.class);
        DamageDealtModifier plain = mock(DamageDealtModifier.class);
        DamageDealtModifier ticking = mock(DamageDealtModifier.class, Mockito.withSettings().extraInterfaces(AdvanceableListener.class));
        when(firingShip.getListeners(DamageDealtModifier.class)).thenReturn(List.of(plain, ticking));

        WeaponDroneFactory.shareDamageListeners(firingShip, drone);

        verify(drone).addListener(plain);
        verify(drone, never()).addListener(ticking);
        ArgumentCaptor<Object> added = ArgumentCaptor.forClass(Object.class);
        verify(drone, Mockito.times(2)).addListener(added.capture());
        Object passThrough = added.getAllValues().get(1);
        assertFalse(passThrough instanceof AdvanceableListener);
        BeamAPI beam = mock(BeamAPI.class);
        CombatEntityAPI target = mock(CombatEntityAPI.class);
        DamageAPI damage = mock(DamageAPI.class);
        when(ticking.modifyDamageDealt(beam, target, damage, new Vector2f(), true)).thenReturn("ewm_dam_mod");

        String result = ((DamageDealtModifier) passThrough).modifyDamageDealt(beam, target, damage, new Vector2f(), true);

        assertEquals("ewm_dam_mod", result);
    }

    @Test
    void theDronesOwnCopyOfATickingListenerIsSwappedForTheFiringShipsSoBonusesReadTheFiringShipsFlux() {
        ShipAPI firingShip = mock(ShipAPI.class);
        ShipAPI drone = mock(ShipAPI.class);
        DamageDealtModifier ticking = mock(DamageDealtModifier.class, Mockito.withSettings().extraInterfaces(AdvanceableListener.class));
        when(firingShip.getListeners(DamageDealtModifier.class)).thenReturn(List.of(ticking));

        WeaponDroneFactory.shareDamageListeners(firingShip, drone);

        InOrder order = Mockito.inOrder(drone);
        order.verify(drone).removeListenerOfClass(ticking.getClass());
        order.verify(drone).addListener(any(WeaponDroneFactory.SharedDamageModifier.class));
    }

    @Test
    void replacesTheOfficerCopysOwnInstanceOfAListenerWithTheFiringShipsSoItReadsTheRealShip() {
        ShipAPI firingShip = mock(ShipAPI.class);
        ShipAPI drone = mock(ShipAPI.class);
        DamageDealtModifier listener = mock(DamageDealtModifier.class);
        when(firingShip.getListeners(DamageDealtModifier.class)).thenReturn(List.of(listener));

        WeaponDroneFactory.shareDamageListeners(firingShip, drone);

        InOrder order = Mockito.inOrder(drone);
        order.verify(drone).removeListenerOfClass(listener.getClass());
        order.verify(drone).addListener(listener);
    }

    @Test
    void neverSharesTheRefractionListenerSoDroneHitsAreNeverReducedOrRefractedTwice() {
        ShipAPI firingShip = mock(ShipAPI.class);
        ShipAPI drone = mock(ShipAPI.class);
        DamageDealtModifier refraction = new RefractionListener(firingShip, mock(RefractionDrones.class));
        when(firingShip.getListeners(DamageDealtModifier.class)).thenReturn(List.of(refraction));

        WeaponDroneFactory.shareDamageListeners(firingShip, drone);

        verify(drone, never()).addListener(any());
    }
}
