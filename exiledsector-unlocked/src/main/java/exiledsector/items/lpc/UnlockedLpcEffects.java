package exiledsector.items.lpc;

import exiledsector.items.ItemEffects;
import exiledsector.items.ItemType;
import exiledsector.modifiers.ModifierEffect;
import exiledsector.modifiers.ModifierEffects;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class UnlockedLpcEffects implements ModifierEffects {

    public static final UnlockedLpcEffects RESOLVER = new UnlockedLpcEffects(List.of(UnlockedLpcModifier.values()));

    private final Map<String, ModifierEffect> effectsByName;

    private UnlockedLpcEffects(List<ModifierEffect> effects) {
        effectsByName = effects.stream().collect(Collectors.toUnmodifiableMap(ModifierEffect::name, Function.identity()));
    }

    public static void register() {
        ItemEffects.register(ItemType.LPC, RESOLVER);
    }

    @Override
    public ModifierEffect byName(String effectName) {
        return effectName == null ? null : effectsByName.get(effectName);
    }
}
