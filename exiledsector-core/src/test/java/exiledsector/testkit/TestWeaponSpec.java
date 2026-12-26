package exiledsector.testkit;

import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.MissileSpecAPI;
import com.fs.starfarer.api.loading.ProjectileSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

public final class TestWeaponSpec {

    private static final float NOT_A_BURST_WEAPON = -1f;

    private String weaponId = "test_weapon";
    private String weaponName;
    private WeaponSize size = WeaponSize.SMALL;
    private WeaponType type = WeaponType.BALLISTIC;
    private DamageType damageType = DamageType.KINETIC;
    private boolean beam;
    private final EnumSet<AIHints> hints = EnumSet.noneOf(AIHints.class);
    private final Set<String> tags = new LinkedHashSet<>();
    private float maxRange = 500f;
    private float turnRate = 30f;
    private int maxAmmo;
    private float ammoPerSecond;
    private float dps;
    private Float sustainedDps;
    private float burstDamage = NOT_A_BURST_WEAPON;
    private float burstFireDuration;
    private float damagePerShot;
    private float empPerShot;
    private float empPerSecond;
    private float fluxPerDamage;
    private float rateOfFire;
    private int tier;
    private float rarity = 1f;
    private String manufacturer;
    private Object projectileSpec;
    private float projectileSpeed;
    private float spreadBuildup;
    private float ordnancePoints;

    private TestWeaponSpec() {
    }

    public static TestWeaponSpec weapon(String weaponId) {
        return new TestWeaponSpec().weaponId(weaponId);
    }

    public TestWeaponSpec weaponId(String weaponId) {
        this.weaponId = weaponId;
        return this;
    }

    public TestWeaponSpec name(String weaponName) {
        this.weaponName = weaponName;
        return this;
    }

    public TestWeaponSpec size(WeaponSize size) {
        this.size = size;
        return this;
    }

    public TestWeaponSpec type(WeaponType type) {
        this.type = type;
        return this;
    }

    public TestWeaponSpec damageType(DamageType damageType) {
        this.damageType = damageType;
        return this;
    }

    public TestWeaponSpec beam() {
        this.beam = true;
        return this;
    }

    public TestWeaponSpec hints(AIHints... aiHints) {
        hints.addAll(Arrays.asList(aiHints));
        return this;
    }

    public TestWeaponSpec tags(String... weaponTags) {
        tags.addAll(Arrays.asList(weaponTags));
        return this;
    }

    public TestWeaponSpec tier(int tier) {
        this.tier = tier;
        return this;
    }

    public TestWeaponSpec rarity(float rarity) {
        this.rarity = rarity;
        return this;
    }

    public TestWeaponSpec manufacturer(String manufacturer) {
        this.manufacturer = manufacturer;
        return this;
    }

    public TestWeaponSpec range(float maxRange) {
        this.maxRange = maxRange;
        return this;
    }

    public TestWeaponSpec turnRate(float turnRate) {
        this.turnRate = turnRate;
        return this;
    }

    public TestWeaponSpec ammo(int maxAmmo, float ammoPerSecond) {
        this.maxAmmo = maxAmmo;
        this.ammoPerSecond = ammoPerSecond;
        return this;
    }

    public TestWeaponSpec dps(float dps) {
        this.dps = dps;
        return this;
    }

    public TestWeaponSpec sustainedDps(float sustainedDps) {
        this.sustainedDps = sustainedDps;
        return this;
    }

    public TestWeaponSpec burst(float burstDamage, float burstFireDuration) {
        this.burstDamage = burstDamage;
        this.burstFireDuration = burstFireDuration;
        return this;
    }

    public TestWeaponSpec damagePerShot(float damagePerShot) {
        this.damagePerShot = damagePerShot;
        return this;
    }

    public TestWeaponSpec emp(float empPerShot, float empPerSecond) {
        this.empPerShot = empPerShot;
        this.empPerSecond = empPerSecond;
        return this;
    }

    public TestWeaponSpec fluxPerDamage(float fluxPerDamage) {
        this.fluxPerDamage = fluxPerDamage;
        return this;
    }

    public TestWeaponSpec ordnancePoints(float ordnancePoints) {
        this.ordnancePoints = ordnancePoints;
        return this;
    }

    public TestWeaponSpec rateOfFire(float shotsPerSecond) {
        this.rateOfFire = shotsPerSecond;
        return this;
    }

    public TestWeaponSpec projectileSpeed(float projectileSpeed) {
        this.projectileSpeed = projectileSpeed;
        return this;
    }

    public TestWeaponSpec spreadBuildup(float spreadPerShot) {
        this.spreadBuildup = spreadPerShot;
        return this;
    }

    public TestWeaponSpec projectile(float damagePerProjectile) {
        ProjectileSpecAPI shotSpec = TestMocks.mock(ProjectileSpecAPI.class);
        DamageAPI damage = damageOf(damagePerProjectile);
        when(shotSpec.getDamage()).thenReturn(damage);
        projectileSpec = shotSpec;
        return this;
    }

    public TestWeaponSpec missile(float damagePerMissile) {
        return missile(damagePerMissile, null);
    }

    public TestWeaponSpec mirv(float damagePerSubmunition, int submunitions) {
        try {
            JSONObject behavior = new JSONObject().put("behavior", "MIRV").put("damage", damagePerSubmunition).put("numShots", submunitions);
            return missile(damagePerSubmunition, behavior);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private TestWeaponSpec missile(float damagePerMissile, JSONObject behavior) {
        MissileSpecAPI missileSpec = TestMocks.mock(MissileSpecAPI.class);
        DamageAPI damage = damageOf(damagePerMissile);
        when(missileSpec.getDamage()).thenReturn(damage);
        when(missileSpec.getBehaviorJSON()).thenReturn(behavior);
        projectileSpec = missileSpec;
        return this;
    }

    private static DamageAPI damageOf(float damagePerHit) {
        DamageAPI damage = TestMocks.mock(DamageAPI.class);
        when(damage.getDamage()).thenReturn(damagePerHit);
        return damage;
    }

    public WeaponSpecAPI build() {
        DerivedWeaponStatsAPI derived = TestMocks.mock(DerivedWeaponStatsAPI.class);
        float sustained = sustainedDps == null ? dps : sustainedDps;
        when(derived.getDps()).thenReturn(dps);
        when(derived.getSustainedDps()).thenReturn(sustained);
        when(derived.getBurstDamage()).thenReturn(burstDamage);
        when(derived.getBurstFireDuration()).thenReturn(burstFireDuration);
        when(derived.getDamagePerShot()).thenReturn(damagePerShot);
        when(derived.getEmpPerShot()).thenReturn(empPerShot);
        when(derived.getEmpPerSecond()).thenReturn(empPerSecond);
        when(derived.getFluxPerDam()).thenReturn(fluxPerDamage);
        when(derived.getFluxPerSecond()).thenReturn(dps * fluxPerDamage);
        when(derived.getSustainedFluxPerSecond()).thenReturn(sustained * fluxPerDamage);
        when(derived.getRoF()).thenReturn(rateOfFire);

        WeaponSpecAPI spec = TestMocks.mock(WeaponSpecAPI.class);
        when(spec.getWeaponId()).thenReturn(weaponId);
        when(spec.getWeaponName()).thenReturn(weaponName == null ? weaponId : weaponName);
        when(spec.getSize()).thenReturn(size);
        when(spec.getType()).thenReturn(type);
        when(spec.getMountType()).thenReturn(type);
        when(spec.getDamageType()).thenReturn(damageType);
        when(spec.isBeam()).thenReturn(beam);
        when(spec.getAIHints()).thenReturn(EnumSet.copyOf(hints));
        when(spec.getTags()).thenReturn(Collections.unmodifiableSet(new LinkedHashSet<>(tags)));
        when(spec.hasTag(anyString())).thenAnswer(call -> tags.contains(call.<String>getArgument(0)));
        when(spec.getMaxRange()).thenReturn(maxRange);
        when(spec.getTurnRate()).thenReturn(turnRate);
        when(spec.usesAmmo()).thenReturn(maxAmmo > 0);
        when(spec.getMaxAmmo()).thenReturn(maxAmmo);
        when(spec.getAmmoPerSecond()).thenReturn(ammoPerSecond);
        when(spec.getDerivedStats()).thenReturn(derived);
        when(spec.getProjectileSpec()).thenReturn(projectileSpec);
        when(spec.getSpreadBuildup()).thenReturn(spreadBuildup);
        if (projectileSpec instanceof ProjectileSpecAPI shotSpec) {
            when(shotSpec.getMoveSpeed(any(), any())).thenReturn(projectileSpeed);
        }
        when(spec.getTier()).thenReturn(tier);
        when(spec.getRarity()).thenReturn(rarity);
        when(spec.getManufacturer()).thenReturn(manufacturer);
        when(spec.getAutofitCategory()).thenReturn(autofitCategory());
        when(spec.getAutofitCategoriesInPriorityOrder()).thenReturn(autofitCategoriesInPriorityOrder());
        OrdnanceCost ordnanceCost = new OrdnanceCost(ordnancePoints, size, type, beam, hints.contains(AIHints.PD));
        when(spec.getOrdnancePointCost(any(), any())).thenAnswer(call -> ordnanceCost.on(call.getArgument(0), call.getArgument(1)));
        when(spec.getOrdnancePointCost(any())).thenAnswer(call -> ordnanceCost.on(call.getArgument(0), null));
        return spec;
    }

    private record OrdnanceCost(float basePoints, WeaponSize size, WeaponType type, boolean beam, boolean pointDefense) {

        float on(MutableCharacterStatsAPI characterStats, MutableShipStatsAPI shipStats) {
            float cost = basePoints;
            if (characterStats != null) {
                cost = withCharacterStats(cost, characterStats);
            }
            DynamicStatsAPI dynamicStats = shipStats == null ? null : shipStats.getDynamic();
            if (dynamicStats != null && size != null) {
                String sizeKey = size.name().toLowerCase(Locale.ROOT);
                if (type == WeaponType.BALLISTIC || type == WeaponType.ENERGY || type == WeaponType.MISSILE) {
                    cost = dynamicStats.getValue(sizeKey + "_" + type.name().toLowerCase(Locale.ROOT) + "_mod", cost);
                }
                if (beam) {
                    cost = dynamicStats.getValue(sizeKey + "_beam_mod", cost);
                }
                if (pointDefense) {
                    cost = dynamicStats.getValue(sizeKey + "_pd_mod", cost);
                }
            }
            return Math.max(0f, Math.round(cost));
        }

        private float withCharacterStats(float cost, MutableCharacterStatsAPI characterStats) {
            StatBonus sizeCost = size == null ? null : switch (size) {
                case SMALL -> characterStats.getSmallWeaponOPCost();
                case MEDIUM -> characterStats.getMediumWeaponOPCost();
                case LARGE -> characterStats.getLargeWeaponOPCost();
            };
            float sizedCost = sizeCost == null ? cost : sizeCost.computeEffective(cost);
            MutableStat costMult = characterStats.getWeaponOPCostMult();
            return Math.round(costMult == null ? sizedCost : sizedCost * costMult.getModifiedValue());
        }
    }

    private String autofitCategory() {
        int highestLevel = 0;
        String category = null;
        for (String tag : tags) {
            int level = autofitLevel(tag);
            if (level > highestLevel) {
                highestLevel = level;
                category = tag.replaceAll("[0-9]", "");
            }
        }
        return category;
    }

    private List<String> autofitCategoriesInPriorityOrder() {
        List<String> categories = new ArrayList<>();
        for (String tag : tags) {
            if (autofitLevel(tag) >= 0) {
                categories.add(tag);
            }
        }
        categories.sort(Comparator.comparingInt(TestWeaponSpec::autofitLevel).reversed());
        return categories;
    }

    private static int autofitLevel(String tag) {
        String digits = tag.replaceAll("[^0-9]", "");
        try {
            return digits.isEmpty() ? -1 : Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
