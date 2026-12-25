package exiledsector.items.weapon;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.loading.ProjectileWeaponSpecAPI;
import com.fs.starfarer.api.loading.Description;
import exiledsector.items.unlocked.spec.OwnDescriptions;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WeaponSpecCopierTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final Map<String, Object> descriptionsByKey = new HashMap<>();

    @BeforeEach
    void storeDescriptions() {
        SettingsAPI settings = game.settings();
        when(settings.getSpec(eq(Description.class), anyString(), eq(true)))
                .thenAnswer(call -> descriptionsByKey.get(call.<String>getArgument(1)));
        doAnswer(call -> {
            if (descriptionsByKey.putIfAbsent(call.getArgument(1), call.getArgument(2)) != null) {
                throw new IllegalStateException("a description already exists under " + call.getArgument(1));
            }
            return null;
        })
                .when(settings).putSpec(eq(Description.class), anyString(), any());
    }

    public abstract static class ShallowCloningSpec implements ProjectileWeaponSpecAPI, Cloneable {

        private String sameTextAsId;
        private String weaponId;
        private Set<String> tags = new LinkedHashSet<>();
        private DerivedStats derivedStats;
        private Object projectileSpec;

        void setUp(String id, DerivedStats stats, Object projectile) {
            weaponId = id;
            sameTextAsId = id;
            tags = new LinkedHashSet<>();
            derivedStats = stats;
            projectileSpec = projectile;
        }

        @Override
        public String getWeaponId() {
            return weaponId;
        }

        @Override
        public Set<String> getTags() {
            return tags;
        }

        @Override
        public void addTag(String tag) {
            tags.add(tag);
        }

        @Override
        public DerivedWeaponStatsAPI getDerivedStats() {
            return derivedStats;
        }

        @Override
        public Object getProjectileSpec() {
            return projectileSpec;
        }

        @Override
        public Object clone() throws CloneNotSupportedException {
            return super.clone();
        }
    }

    public static final class DerivedStats implements DerivedWeaponStatsAPI {

        public WeaponSpecAPI spec;
        public float dps;

        public DerivedStats() {
        }

        @Override
        public float getDps() {
            return dps;
        }

        @Override
        public float getSustainedDps() {
            return dps;
        }

        @Override
        public float getBurstDamage() {
            return 0f;
        }

        @Override
        public float getFluxPerDam() {
            return 0f;
        }

        @Override
        public float getRoF() {
            return 0f;
        }

        @Override
        public float getFluxPerSecond() {
            return 0f;
        }

        @Override
        public float getSustainedFluxPerSecond() {
            return 0f;
        }

        @Override
        public float getEmpPerSecond() {
            return 0f;
        }

        @Override
        public float getDamageOver30Sec() {
            return 0f;
        }

        @Override
        public float getBurstFireDuration() {
            return 0f;
        }

        @Override
        public float getDamagePerShot() {
            return 0f;
        }

        @Override
        public float getEmpPerShot() {
            return 0f;
        }
    }

    public static final class ClonableProjectile implements Cloneable {

        @Override
        public Object clone() {
            return new ClonableProjectile();
        }
    }

    private static ShallowCloningSpec spec(String weaponId, DerivedStats stats, Object projectile) {
        ShallowCloningSpec spec = mock(ShallowCloningSpec.class, CALLS_REAL_METHODS);
        spec.setUp(weaponId, stats, projectile);
        if (stats != null) {
            stats.spec = spec;
        }
        return spec;
    }

    @Test
    void theCopyGetsTheNewIdAndTheBaseKeepsItsOwn() throws Throwable {
        ShallowCloningSpec baseSpec = spec("lightmortar", null, null);

        WeaponSpecAPI copiedSpec = WeaponSpecCopier.copy(baseSpec, "exiledSector_weapon_abc");

        assertEquals("exiledSector_weapon_abc", copiedSpec.getWeaponId());
        assertEquals("lightmortar", baseSpec.getWeaponId());
        assertEquals("lightmortar", ((ShallowCloningSpec) copiedSpec).sameTextAsId);
    }

    @Test
    void tagsAddedToTheCopyStayOffTheBase() throws Throwable {
        ShallowCloningSpec baseSpec = spec("lightmortar", null, null);
        baseSpec.addTag("base_tag");

        WeaponSpecAPI copiedSpec = WeaponSpecCopier.copy(baseSpec, "exiledSector_weapon_abc");
        copiedSpec.addTag("copy_tag");

        assertTrue(copiedSpec.getTags().contains("base_tag"));
        assertFalse(baseSpec.getTags().contains("copy_tag"));
    }

    @Test
    void theCopyHasItsOwnDerivedStatsPointingAtItself() throws Throwable {
        DerivedStats baseStats = new DerivedStats();
        baseStats.dps = 120f;
        ShallowCloningSpec baseSpec = spec("lightmortar", baseStats, null);

        WeaponSpecAPI copiedSpec = WeaponSpecCopier.copy(baseSpec, "exiledSector_weapon_abc");
        DerivedStats copiedStats = (DerivedStats) copiedSpec.getDerivedStats();
        copiedStats.dps = 200f;

        assertNotSame(baseStats, copiedStats);
        assertSame(copiedSpec, copiedStats.spec);
        assertSame(baseSpec, baseStats.spec);
        assertEquals(120f, baseStats.dps);
    }

    @Test
    void aProjectileWeaponCopyGetsItsOwnProjectileSpec() throws Throwable {
        ClonableProjectile baseProjectile = new ClonableProjectile();
        ShallowCloningSpec baseSpec = spec("lightmortar", null, baseProjectile);

        WeaponSpecAPI copiedSpec = WeaponSpecCopier.copy(baseSpec, "exiledSector_weapon_abc");

        Object copiedProjectile = ((ProjectileWeaponSpecAPI) copiedSpec).getProjectileSpec();
        assertTrue(copiedProjectile instanceof ClonableProjectile);
        assertNotSame(baseProjectile, copiedProjectile);
        assertSame(baseProjectile, baseSpec.getProjectileSpec());
    }

    @Test
    void theCopyShowsTheBaseWeaponsDescription() throws Throwable {
        Description baseDescription = new Description("lightmortar", Description.Type.WEAPON);
        baseDescription.setText1("Base text.");
        descriptionsByKey.put("lightmortar_WEAPON", baseDescription);

        WeaponSpecCopier.copy(spec("lightmortar", null, null), "exiledSector_weapon_abc");

        assertEquals("Base text.", ((Description) descriptionsByKey.get("exiledSector_weapon_abc_WEAPON")).getText1());
    }

    @Test
    void aUniqueDescriptionReplacesTheMainTextOfItsOwnCopyOnly() throws Throwable {
        Description baseDescription = new Description("lightmortar", Description.Type.WEAPON);
        baseDescription.setText1("Base text.");
        baseDescription.setText2("Base second text.");
        descriptionsByKey.put("lightmortar_WEAPON", baseDescription);
        WeaponSpecCopier.copy(spec("lightmortar", null, null), "exiledSector_weapon_abc");

        OwnDescriptions.write("exiledSector_weapon_abc", Description.Type.WEAPON, "Unique text.");

        Description uniqueDescription = (Description) descriptionsByKey.get("exiledSector_weapon_abc_WEAPON");
        assertEquals("Unique text.", uniqueDescription.getText1());
        assertEquals("Base second text.", uniqueDescription.getText2());
        assertEquals("Base text.", baseDescription.getText1());
    }

    @Test
    void copyingAgainPutsTheBaseDescriptionBackOverAnEarlierUniqueText() throws Throwable {
        Description baseDescription = new Description("lightmortar", Description.Type.WEAPON);
        baseDescription.setText1("Base text.");
        descriptionsByKey.put("lightmortar_WEAPON", baseDescription);
        WeaponSpecCopier.copy(spec("lightmortar", null, null), "exiledSector_weapon_abc");
        OwnDescriptions.write("exiledSector_weapon_abc", Description.Type.WEAPON, "Unique text.");

        WeaponSpecCopier.copy(spec("lightmortar", null, null), "exiledSector_weapon_abc");

        assertEquals("Base text.", ((Description) descriptionsByKey.get("exiledSector_weapon_abc_WEAPON")).getText1());
    }

    @Test
    void copyingAgainFromAWeaponWithoutADescriptionDropsAnEarlierUniqueText() throws Throwable {
        WeaponSpecCopier.copy(spec("lightmortar", null, null), "exiledSector_weapon_abc");
        OwnDescriptions.write("exiledSector_weapon_abc", Description.Type.WEAPON, "Unique text.");

        WeaponSpecCopier.copy(spec("lightmortar", null, null), "exiledSector_weapon_abc");

        Description copied = (Description) descriptionsByKey.get("exiledSector_weapon_abc_WEAPON");
        assertEquals(new Description("exiledSector_weapon_abc", Description.Type.WEAPON).getText1(), copied.getText1());
    }
}
