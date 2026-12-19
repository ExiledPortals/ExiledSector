package exiledsector.items.drop;

import exiledsector.data.RandomRounding;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.HullItemType;
import exiledsector.items.modifier.ItemOvercharge;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.modifier.ItemRoller;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.items.schematic.ShipSchematic;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.DropType;
import exiledsector.loot.FleetLoss;
import exiledsector.loot.Loot;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

public final class BattleItemDrops {

    static final String SECTION_ITEM_RATE = "hull_item";
    static final float NODES_PER_DOUBLING = 30f;
    static final float BASE_TWO_MODIFIER_SHARE = 1f / 3f;
    static final float MAX_TWO_MODIFIER_SHARE = 0.75f;
    static final float BASE_UNIQUE_SHARE = 1f / 12f;

    public enum Drop {
        MODS_1(SECTION_ITEM_RATE, 1, DropType.HULL_ITEM),
        MODS_2(SECTION_ITEM_RATE, 2, DropType.HULL_ITEM),
        MASTER_SCHEMATIC("master_schematic", 0, DropType.SCHEMATIC);

        private final String rateId;
        private final int modifierCount;
        private final DropType dropType;

        Drop(String rateId, int modifierCount, DropType dropType) {
            this.rateId = rateId;
            this.modifierCount = modifierCount;
            this.dropType = dropType;
        }

        public DropType dropType() {
            return dropType;
        }

        public String rateId() {
            return rateId;
        }

        public int modifierCount() {
            return modifierCount;
        }
    }

    public record Battle(List<FleetLoss> fleetLosses, String uniqueFactionId, float levelScaledShare) {

        public Battle {
            fleetLosses = fleetLosses == null ? List.of() : List.copyOf(fleetLosses);
        }

        public boolean isEmpty() {
            return deploymentPoints() <= 0f;
        }

        float deploymentPoints() {
            return FleetLoss.totalDeploymentPoints(fleetLosses);
        }
    }

    record Planned(Drop drop, HullItemType kind, boolean overcharged) {
    }

    private record Expected(float regular, float overcharged) {

        static final Expected NONE = new Expected(0f, 0f);

        Expected plus(FleetLoss loss, float amount) {
            return loss.rules().overchargesHullItems() ? new Expected(regular, overcharged + amount) : new Expected(regular + amount, overcharged);
        }
    }

    private BattleItemDrops() {
    }

    public static float levelBoost(float averageShipLevel) {
        return 1f + Math.max(0f, averageShipLevel) / NODES_PER_DOUBLING;
    }

    static float twoModifierShare(FleetLoss loss) {
        return Math.min(MAX_TWO_MODIFIER_SHARE, BASE_TWO_MODIFIER_SHARE * levelBoost(loss.averageShipLevel()));
    }

    private static ItemChances chancesOf(FleetLoss loss) {
        return loss.rules().multipliers().chances();
    }

    public static Loot roll(Battle battle, Random random, Predicate<ItemDefinition> uniqueAllowed, boolean sectionItemDropsOpen) {
        if (battle == null || battle.isEmpty()) {
            return Loot.NONE;
        }
        List<ItemData> items = new ArrayList<>();
        List<ShipSchematic> schematics = new ArrayList<>();
        List<HullItemType> kindsWithBasics = sectionItemDropsOpen ? DroppableDefinitions.sectionsWithBasics() : List.of();
        Map<DropType, Float> uniqueChances = new EnumMap<>(DropType.class);
        ToDoubleFunction<DropType> uniqueChanceOf = type -> uniqueChances.computeIfAbsent(type, uniqueType -> uniqueChance(battle, uniqueType));
        for (Planned planned : plan(battle, kindsWithBasics, random, sectionItemDropsOpen)) {
            if (planned.drop() == Drop.MASTER_SCHEMATIC) {
                schematics.add(MasterSchematic.INSTANCE);
            } else {
                ItemData unique = rolledUnique(battle, planned, random, uniqueAllowed, uniqueChanceOf);
                ItemData dropped = unique != null ? unique : rolledBasic(planned, random);
                if (dropped != null) {
                    items.add(overchargedIfPlanned(planned, dropped, random));
                }
            }
        }
        return new Loot(items, schematics, Map.of());
    }

    private static ItemData rolledUnique(Battle battle, Planned planned, Random random, Predicate<ItemDefinition> uniqueAllowed,
                                         ToDoubleFunction<DropType> uniqueChanceOf) {
        Predicate<ItemDefinition> candidates = DroppableDefinitions.uniqueSectionItems(planned.kind(), uniqueAllowed);
        ItemDefinition unique = UniqueDropRoll.roll(random, uniqueChanceOf,
                picker -> DroppableDefinitions.pickUniqueFromFaction(battle.uniqueFactionId(), picker, candidates));
        return unique == null ? null : ItemData.rolled(unique, random.nextLong());
    }

    private static ItemData rolledBasic(Planned planned, Random random) {
        int modifierCount = planned.drop().modifierCount();
        Predicate<ItemDefinition> holdsCount = candidate -> ItemRoller.canRollModifierCount(candidate, modifierCount);
        ItemDefinition definition = planned.kind() == null ? DroppableDefinitions.pickSectionItemBasic(random, holdsCount)
                : DroppableDefinitions.pickBasicOfKind(planned.kind(), random, holdsCount);
        return definition == null ? null : ItemData.rolled(definition, random.nextLong(), ItemRoll.withModifierCount(modifierCount));
    }

    private static ItemData overchargedIfPlanned(Planned planned, ItemData item, Random random) {
        return planned.overcharged() ? ItemOvercharge.overcharge(item, random) : item;
    }

    static List<Planned> plan(Battle battle, List<HullItemType> kindsWithBasics, Random random, boolean sectionItemDropsOpen) {
        List<Planned> planned = new ArrayList<>();
        float battleDeploymentPoints = battle.deploymentPoints();
        boolean anyOvercharging = battle.fleetLosses().stream().anyMatch(loss -> loss.rules().overchargesHullItems());
        for (Drop drop : Drop.values()) {
            if (!allowed(drop, sectionItemDropsOpen)) {
                continue;
            }
            Expected expected = Expected.NONE;
            for (FleetLoss loss : battle.fleetLosses()) {
                expected = expected.plus(loss, plannedExpected(loss, drop, battleDeploymentPoints, battle.levelScaledShare()));
            }
            addPlanned(planned, drop, null, expected, anyOvercharging, random);
        }
        for (HullItemType kind : kindsWithBasics) {
            for (Drop drop : Drop.values()) {
                if (drop.modifierCount() == 0) {
                    continue;
                }
                Expected expected = Expected.NONE;
                for (FleetLoss loss : battle.fleetLosses()) {
                    expected = expected.plus(loss,
                            expected(loss, drop, battleDeploymentPoints, battle.levelScaledShare())
                                    * chancesOf(loss).extraOverParent(DropType.forHullItemType(kind)) / kindsWithBasics.size());
                }
                addPlanned(planned, drop, kind, expected, anyOvercharging, random);
            }
        }
        return planned;
    }

    private static void addPlanned(List<Planned> planned, Drop drop, HullItemType kind, Expected expected, boolean anyOvercharging, Random random) {
        addPlanned(planned, drop, kind, false, RandomRounding.round(expected.regular(), random));
        if (anyOvercharging) {
            addPlanned(planned, drop, kind, true, RandomRounding.round(expected.overcharged(), random));
        }
    }

    static boolean allowed(Drop drop, boolean sectionItemDropsOpen) {
        return switch (drop) {
            case MASTER_SCHEMATIC -> MasterSchematic.required();
            default -> sectionItemDropsOpen;
        };
    }

    private static float expected(FleetLoss loss, Drop drop, float battleDeploymentPoints, float levelScaledShare) {
        BattleLootRates.Rate rate = BattleLootRates.rate(drop.rateId());
        if (rate == null) {
            return 0f;
        }
        float modifierShare = switch (drop) {
            case MODS_1 -> 1f - twoModifierShare(loss);
            case MODS_2 -> twoModifierShare(loss);
            default -> 1f;
        };
        float itemQuantityMult = drop.dropType() == DropType.HULL_ITEM ? loss.itemQuantityMult() : 1f;
        return rate.expectedFrom(loss, battleDeploymentPoints, levelScaledShare) * modifierShare * itemQuantityMult;
    }

    private static float plannedExpected(FleetLoss loss, Drop drop, float battleDeploymentPoints, float levelScaledShare) {
        return expected(loss, drop, battleDeploymentPoints, levelScaledShare) * chancesOf(loss).quantity(drop.dropType());
    }

    static float uniqueChance(Battle battle, DropType uniqueType) {
        float battleDeploymentPoints = battle.deploymentPoints();
        float sectionItems = 0f;
        float uniques = 0f;
        for (FleetLoss loss : battle.fleetLosses()) {
            float lossSectionItems = plannedExpected(loss, Drop.MODS_1, battleDeploymentPoints, battle.levelScaledShare())
                    + plannedExpected(loss, Drop.MODS_2, battleDeploymentPoints, battle.levelScaledShare());
            sectionItems += lossSectionItems;
            uniques += lossSectionItems * UniqueDropRoll.conversionChance(BASE_UNIQUE_SHARE, chancesOf(loss), uniqueType);
        }
        return sectionItems > 0f ? uniques / sectionItems : 0f;
    }

    private static void addPlanned(List<Planned> planned, Drop drop, HullItemType kind, boolean overcharged, int count) {
        for (int i = 0; i < count; i++) {
            planned.add(new Planned(drop, kind, overcharged));
        }
    }
}
