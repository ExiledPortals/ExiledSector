package exiledsector.items.weapon;

import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.items.Item;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.SlottedRoll;
import exiledsector.modifiers.ModifierEffect;
import exiledsector.modifiers.ModifierEffects;
import exiledsector.modifiers.ScaleContext;
import exiledsector.ui.refit.InjectionGuard;
import org.apache.log4j.Logger;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public final class UnlockedWeaponSpecs {

    public static final String ID_PREFIX = "exiledSector_weapon_";
    public static final String MARKER_TAG = "exiledSector_unlocked_weapon";
    static final List<String> HIDING_TAGS = List.of(Tags.NO_DROP, Tags.NO_BP_DROP, Tags.WEAPON_NO_SELL, Tags.HIDE_IN_CODEX,
            Tags.INVISIBLE_IN_CODEX, MARKER_TAG);
    private static final Logger LOG = Logger.getLogger(UnlockedWeaponSpecs.class);
    private static final InjectionGuard GUARD = new InjectionGuard(UnlockedWeaponSpecs.class,
            "[ExiledSector] DRM-unlocked weapons are disabled: their weapon specs could not be copied");

    @FunctionalInterface
    interface SpecCopier {
        WeaponSpecAPI copy(WeaponSpecAPI baseSpec, String copyId) throws Throwable;
    }

    private static volatile WeaponSpecRegistry registry = new GameWeaponSpecRegistry();
    private static volatile SpecCopier copier = WeaponSpecCopier::copy;

    private UnlockedWeaponSpecs() {
    }

    static void useRegistry(WeaponSpecRegistry replacement) {
        registry = replacement;
    }

    static void useCopier(SpecCopier replacement) {
        copier = replacement;
    }

    public static boolean available() {
        return !GUARD.failed();
    }

    public static String newUid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    public static String specId(String weaponUid) {
        return ID_PREFIX + weaponUid;
    }

    public static boolean isUnlockedWeaponId(String weaponId) {
        return weaponId != null && weaponId.startsWith(ID_PREFIX);
    }

    public static String uidOf(String weaponId) {
        return isUnlockedWeaponId(weaponId) ? weaponId.substring(ID_PREFIX.length()) : null;
    }

    public static WeaponSpecAPI baseSpec(String baseWeaponId) {
        return baseWeaponId == null || isUnlockedWeaponId(baseWeaponId) ? null : find(baseWeaponId);
    }

    public static WeaponSpecAPI spec(String weaponUid) {
        return weaponUid == null ? null : find(specId(weaponUid));
    }

    // java:S1181: the registry reaches into the game's own weapon table; any failure there disables the family instead of the game
    @SuppressWarnings("java:S1181")
    private static WeaponSpecAPI find(String weaponId) {
        if (GUARD.failed()) {
            return null;
        }
        try {
            return registry.find(weaponId);
        } catch (Throwable e) {
            GUARD.disable(e);
            return null;
        }
    }

    public static void registerIndexed() {
        int registeredCount = 0;
        for (UnlockedWeaponIndex.Entry entry : UnlockedWeaponIndex.shared().entries()) {
            if (register(entry.weaponUid(), entry.baseWeaponId()) != null) {
                registeredCount++;
            }
        }
        LOG.info("[ExiledSector] Registered " + registeredCount + " DRM-unlocked weapon specs from the index");
    }

    // java:S1181: copying a spec reflects into the game's spec classes; any failure disables the family instead of the game
    @SuppressWarnings("java:S1181")
    public static WeaponSpecAPI register(String weaponUid, String baseWeaponId) {
        WeaponSpecAPI baseSpec = baseSpec(baseWeaponId);
        if (baseSpec == null || weaponUid == null || GUARD.failed()) {
            return null;
        }
        try {
            WeaponSpecAPI copiedSpec = copier.copy(baseSpec, specId(weaponUid));
            HIDING_TAGS.forEach(copiedSpec::addTag);
            registry.put(copiedSpec.getWeaponId(), copiedSpec);
            return copiedSpec;
        } catch (Throwable e) {
            GUARD.disable(e);
            return null;
        }
    }

    public static boolean track(UnlockedWeapon weapon) {
        if (weapon.weaponUid() == null || weapon.baseWeaponId() == null) {
            return false;
        }
        if (!UnlockedWeaponIndex.shared().contains(weapon.weaponUid())) {
            try {
                UnlockedWeaponIndex.shared().append(weapon.weaponUid(), weapon.baseWeaponId());
            } catch (IOException | RuntimeException e) {
                LOG.error("[ExiledSector] Could not add DRM-unlocked weapon " + weapon.weaponUid() + " to the index", e);
                return false;
            }
        }
        return rebuild(weapon);
    }

    public static boolean rebuild(UnlockedWeapon weapon) {
        WeaponSpecAPI rebuiltSpec = register(weapon.weaponUid(), weapon.baseWeaponId());
        if (rebuiltSpec == null) {
            return false;
        }
        if (ExiledSector.domainEnabledFor(ItemType.WEAPON)) {
            applyModifiers(weapon, rebuiltSpec);
            if (weapon.rarity() == ItemRarity.UNIQUE) {
                rebuiltSpec.setWeaponName(weapon.displayName().title());
            }
        }
        return true;
    }

    public static void rebuildAll(Collection<Item> items) {
        for (Item item : items) {
            if (item instanceof UnlockedWeapon weapon) {
                track(weapon);
            }
        }
    }

    static void applyModifiers(UnlockedWeapon weapon, WeaponSpecAPI spec) {
        ModifierEffects effects = weapon.modifierEffects();
        ScaleContext context = weapon.scaleContext(null);
        for (SlottedRoll slottedRoll : weapon.rolls()) {
            ModifierEffect resolvedEffect = slottedRoll.roll().effect(effects);
            if (resolvedEffect instanceof WeaponSpecEffect specEffect) {
                float rolledMagnitude = slottedRoll.roll().magnitude();
                specEffect.applyTo(spec, slottedRoll.line() == null ? rolledMagnitude : slottedRoll.line().valueFor(rolledMagnitude, context));
            }
        }
    }
}
