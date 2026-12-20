package exiledsector.items.weapon;

import exiledsector.items.ItemEffects;
import exiledsector.items.ItemType;
import exiledsector.modifiers.ModifierEffect;
import exiledsector.modifiers.ModifierEffects;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class UnlockedWeaponEffects implements ModifierEffects {

    public static final UnlockedWeaponEffects RESOLVER = new UnlockedWeaponEffects(List.of(UnlockedWeaponModifier.values()));

    private final Map<String, ModifierEffect> effectsByName;

    private UnlockedWeaponEffects(List<ModifierEffect> effects) {
        effectsByName = effects.stream().collect(Collectors.toUnmodifiableMap(ModifierEffect::name, Function.identity()));
    }

    public static void register() {
        ItemEffects.register(ItemType.WEAPON, RESOLVER);
    }

    @Override
    public ModifierEffect byName(String effectName) {
        return effectName == null ? null : effectsByName.get(effectName);
    }
}
