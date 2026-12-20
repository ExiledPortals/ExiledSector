package exiledsector.items.weapon;

import exiledsector.items.unlocked.UnlockedItemLines;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.unlocked.GameSpecTable;
import exiledsector.items.unlocked.PrivateSpecFamily;
import exiledsector.items.unlocked.SpecRegistry;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

public final class UnlockedWeaponSpecs {

    public static final String ID_PREFIX = "exiledSector_weapon_";
    public static final String MARKER_TAG = "exiledSector_unlocked_weapon";
    static final List<String> HIDING_TAGS = List.of(Tags.NO_DROP, Tags.NO_BP_DROP, Tags.WEAPON_NO_SELL, Tags.HIDE_IN_CODEX,
            Tags.INVISIBLE_IN_CODEX, MARKER_TAG);

    static final PrivateSpecFamily<WeaponSpecAPI, UnlockedWeapon> FAMILY = new PrivateSpecFamily<>(
            new PrivateSpecFamily.Shape<>("w", ID_PREFIX, HIDING_TAGS, ItemType.WEAPON, UnlockedWeapon.class, WeaponSpecAPI::getWeaponId,
                    WeaponSpecAPI::addTag, UnlockedWeaponSpecs::applyRecord, "weapons"),
            new GameSpecTable<>(WeaponSpecAPI.class, () -> Global.getSettings().getAllWeaponSpecs(), WeaponSpecAPI::getWeaponId),
            WeaponSpecCopier::copy);

    private UnlockedWeaponSpecs() {
    }

    static void useRegistry(SpecRegistry<WeaponSpecAPI> replacement) {
        FAMILY.useRegistry(replacement);
    }

    static void useCopier(PrivateSpecFamily.SpecCopier<WeaponSpecAPI> replacement) {
        FAMILY.useCopier(replacement);
    }

    public static boolean available() {
        return FAMILY.available();
    }

    public static String newUid() {
        return PrivateSpecFamily.newUid();
    }

    public static String specId(String weaponUid) {
        return FAMILY.specId(weaponUid);
    }

    public static boolean isUnlockedWeaponId(String weaponId) {
        return FAMILY.isPrivateId(weaponId);
    }

    public static String uidOf(String weaponId) {
        return FAMILY.uidOf(weaponId);
    }

    public static WeaponSpecAPI baseSpec(String baseWeaponId) {
        return FAMILY.baseSpec(baseWeaponId);
    }

    public static WeaponSpecAPI spec(String weaponUid) {
        return FAMILY.spec(weaponUid);
    }

    public static void registerIndexed() {
        FAMILY.registerIndexed();
    }

    public static WeaponSpecAPI register(String weaponUid, String baseWeaponId) {
        return FAMILY.register(weaponUid, baseWeaponId);
    }

    public static boolean track(UnlockedWeapon weapon) {
        return FAMILY.track(weapon);
    }

    public static boolean rebuild(UnlockedWeapon weapon) {
        return FAMILY.rebuild(weapon);
    }

    public static void rebuildAll(Collection<Item> items) {
        FAMILY.rebuildAll(items);
    }

    public static String modifiedName(String baseWeaponName) {
        return I18n.forGameText(() -> Translation.msg("unlockedWeapon.name").arg("weapon", baseWeaponName).text());
    }

    public static int countFitting(List<UnlockedWeapon> storedWeapons, Predicate<WeaponSpecAPI> fitsMount) {
        int fittingCount = 0;
        for (UnlockedWeapon weapon : storedWeapons) {
            WeaponSpecAPI spec = spec(weapon.weaponUid());
            if (spec != null && fitsMount.test(spec)) {
                fittingCount++;
            }
        }
        return fittingCount;
    }

    private static void applyRecord(UnlockedWeapon weapon, WeaponSpecAPI spec) {
        applyModifiers(weapon, spec);
        if (weapon.rarity() == ItemRarity.UNIQUE) {
            spec.setWeaponName(weapon.displayName().title());
        } else {
            WeaponSpecAPI baseSpec = baseSpec(weapon.baseWeaponId());
            if (baseSpec != null) {
                spec.setWeaponName(modifiedName(baseSpec.getWeaponName()));
            }
        }
    }

    static void applyModifiers(UnlockedWeapon weapon, WeaponSpecAPI spec) {
        WeaponSpecEdit edit = new WeaponSpecEdit(spec);
        List<UnlockedItemLines.Line> lines = UnlockedItemLines.of(weapon);
        for (UnlockedItemLines.Line line : lines.stream().sorted(Comparator.comparingInt(UnlockedWeaponSpecs::specOrder)).toList()) {
            if (line.effect() instanceof WeaponSpecEffect specEffect) {
                specEffect.applyTo(edit, line.value());
            }
        }
        edit.finish();
    }

    private static int specOrder(UnlockedItemLines.Line line) {
        return line.effect() instanceof Enum<?> ordered ? ordered.ordinal() : Integer.MAX_VALUE;
    }
}
