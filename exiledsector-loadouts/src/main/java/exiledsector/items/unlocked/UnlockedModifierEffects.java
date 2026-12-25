package exiledsector.items.unlocked;

import exiledsector.items.ItemEffects;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.ModifierEffect;
import exiledsector.items.modifier.ModifierEffects;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class UnlockedModifierEffects implements ModifierEffects {

    private final ItemType itemType;
    private final Map<String, ModifierEffect> effectsByName;

    public UnlockedModifierEffects(ItemType itemType, List<ModifierEffect> effects) {
        this.itemType = itemType;
        this.effectsByName = effects.stream().collect(Collectors.toUnmodifiableMap(ModifierEffect::name, Function.identity()));
    }

    public void register() {
        ItemEffects.register(itemType, this);
    }

    @Override
    public ModifierEffect byName(String effectName) {
        return effectName == null ? null : effectsByName.get(effectName);
    }
}
