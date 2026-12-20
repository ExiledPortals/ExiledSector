package exiledsector.items.modifier;

import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.HullItemType;
import exiledsector.modifiers.Modifier;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

public final class ModifierParts {

    private static final AtomicReference<Built> CACHED = new AtomicReference<>();

    private record Source(Collection<ItemDefinition> definitions, Collection<Modifier> catalogue, List<Modifier> corruptionPool,
                          Map<String, ModifierSources.Source> reservations, Map<String, List<Modifier>> prototypePools) {

        static Source current() {
            return new Source(ItemDefinitions.all(), ItemModifiers.all(), ItemImplicits.corruptionPool(), ModifierSources.all(),
                    PrototypeImplicits.byBase());
        }

        boolean sameAs(Source other) {
            return definitions == other.definitions && catalogue == other.catalogue && corruptionPool == other.corruptionPool
                    && reservations == other.reservations && prototypePools == other.prototypePools;
        }
    }

    public record Index(Map<String, Set<HullItemType>> partsByModifier, Map<HullItemType, List<Modifier>> modifiersByPart) {

        public List<Modifier> modifiers(HullItemType part) {
            return part == null ? List.of() : modifiersByPart.getOrDefault(part, List.of());
        }
    }

    private record Built(Source source, Index index) {
    }

    private ModifierParts() {
    }

    public static Index index() {
        Source source = Source.current();
        Built cached = CACHED.get();
        if (cached != null && cached.source().sameAs(source)) {
            return cached.index();
        }
        Index built = build(source);
        CACHED.set(new Built(source, built));
        return built;
    }

    private static Index build(Source source) {
        Map<HullItemType, Map<String, Modifier>> modifiersByPart = new EnumMap<>(HullItemType.class);
        for (HullItemType part : HullItemType.sections()) {
            modifiersByPart.put(part, new LinkedHashMap<>());
            ItemImplicits.forType(part).forEach(implicit -> add(modifiersByPart, part, implicit));
        }
        for (ItemDefinition definition : source.definitions()) {
            if (definition.hullItemType() != null && definition.hullItemType().isSection()) {
                definition.pool().forEach(entry -> add(modifiersByPart, definition.hullItemType(), entry.modifier()));
            }
        }
        source.prototypePools().forEach((baseId, pool) -> {
            ItemDefinition base = ItemDefinitions.get(baseId);
            if (base != null && base.isSectionItem()) {
                pool.forEach(implicit -> add(modifiersByPart, base.hullItemType(), implicit));
            }
        });
        for (Modifier implicit : source.corruptionPool()) {
            HullItemType.sections().forEach(part -> add(modifiersByPart, part, implicit));
        }
        source.reservations().forEach((modifierId, reservation) -> {
            Modifier modifier = ItemModifiers.get(modifierId);
            if (modifier != null) {
                reservation.parts().stream().filter(HullItemType::isSection).forEach(part -> add(modifiersByPart, part, modifier));
            }
        });
        Map<String, Set<HullItemType>> partsByModifier = new LinkedHashMap<>();
        Map<HullItemType, List<Modifier>> listedByPart = new EnumMap<>(HullItemType.class);
        modifiersByPart.forEach((part, modifiers) -> {
            listedByPart.put(part, List.copyOf(modifiers.values()));
            for (String modifierId : modifiers.keySet()) {
                partsByModifier.computeIfAbsent(modifierId, id -> EnumSet.noneOf(HullItemType.class)).add(part);
            }
        });
        partsByModifier.replaceAll((modifierId, parts) -> Collections.unmodifiableSet(parts));
        return new Index(Collections.unmodifiableMap(partsByModifier), Collections.unmodifiableMap(listedByPart));
    }

    private static void add(Map<HullItemType, Map<String, Modifier>> modifiersByPart, HullItemType part, Modifier modifier) {
        modifiersByPart.get(part).putIfAbsent(modifier.id(), modifier);
    }
}
