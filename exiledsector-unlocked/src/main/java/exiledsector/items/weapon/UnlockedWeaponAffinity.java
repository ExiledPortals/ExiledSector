package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.ExiledSector;
import exiledsector.effects.ShipEffectContext;
import exiledsector.effects.ShipEffectSource;
import exiledsector.items.ItemType;
import exiledsector.items.unlocked.UnlockedItemLines;
import exiledsector.items.unlocked.UnlockedItemLoan;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class UnlockedWeaponAffinity implements ShipEffectSource {

    public static final UnlockedWeaponAffinity INSTANCE = new UnlockedWeaponAffinity();
    static final String MOD_ID_PREFIX = "exiledSector_unlockedWeaponAffinity_";

    record Origin(String weaponUid) {
    }

    private UnlockedWeaponAffinity() {
    }

    @Override
    public Object cacheKey(ShipEffectContext context) {
        return contributions(context);
    }

    @Override
    public List<EffectContribution> contributions(ShipEffectContext context) {
        if (!ExiledSector.domainEnabledFor(ItemType.WEAPON)) {
            return List.of();
        }
        return contributions(context.variant(), weaponUid -> UnlockedItemLoan.ownedByUid(UnlockedWeapon.class, weaponUid));
    }

    @Override
    public String originName(Object origin, ShipSkillData shipData) {
        UnlockedWeapon record = origin instanceof Origin weaponOrigin
                ? UnlockedItemLoan.ownedByUid(UnlockedWeapon.class, weaponOrigin.weaponUid()) : null;
        return record == null ? null : record.name();
    }

    static List<EffectContribution> contributions(ShipVariantAPI variant, Function<String, UnlockedWeapon> weaponsByUid) {
        Set<String> mountedUids = mountedUids(variant);
        if (mountedUids.isEmpty()) {
            return List.of();
        }
        List<EffectContribution> contributions = new ArrayList<>();
        for (String weaponUid : mountedUids) {
            UnlockedWeapon record = weaponsByUid.apply(weaponUid);
            List<SkillTypeEffect> effects = record == null ? List.of() : affinityEffects(record);
            if (!effects.isEmpty()) {
                contributions.add(new EffectContribution(new Origin(weaponUid), MOD_ID_PREFIX + weaponUid + "_", effects,
                        null, null, false, false));
            }
        }
        return contributions;
    }

    private static Set<String> mountedUids(ShipVariantAPI variant) {
        Set<String> mountedUids = new LinkedHashSet<>();
        if (variant == null) {
            return mountedUids;
        }
        for (String slotId : variant.getFittedWeaponSlots()) {
            String weaponUid = UnlockedWeaponSpecs.uidOf(variant.getWeaponId(slotId));
            if (weaponUid != null) {
                mountedUids.add(weaponUid);
            }
        }
        return mountedUids;
    }

    private static List<SkillTypeEffect> affinityEffects(UnlockedWeapon record) {
        List<SkillTypeEffect> effects = new ArrayList<>();
        for (UnlockedItemLines.Line line : UnlockedItemLines.of(record)) {
            if (line.effect() instanceof UnlockedWeaponModifier modifier) {
                for (SkillEffect shipEffect : modifier.shipEffects()) {
                    effects.add(new SkillTypeEffect(shipEffect, line.value()));
                }
            }
        }
        return effects;
    }
}
