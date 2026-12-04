package exiledsector.items.crafting;

import com.fs.starfarer.api.Global;
import exiledsector.data.EnumKeys;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypes;
import exiledsector.items.ItemUnlock;
import exiledsector.items.UseVerdict;
import exiledsector.items.custody.SocketCustody;
import java.util.List;
import java.util.Random;

public enum ForgeOperation {
    GRAFT {
        @Override
        public List<ForgeChoice> choices(Item item, ForgeInfusions.Source infusion) {
            return ItemForging.graftTypes(item).stream().map(ForgeChoice::itemType).toList();
        }

        @Override
        ForgeResult run(Item item, ForgeChoice choice, ForgeInfusions.Source infusion, Random random) {
            return ForgeResult.ranOn(item, ItemForging.graft(item, choice.itemType(), random) != null);
        }
    },
    EXCISE {
        @Override
        public List<ForgeChoice> choices(Item item, ForgeInfusions.Source infusion) {
            return ItemForging.excisable(item).stream().map(ForgeChoice::modifier).toList();
        }

        @Override
        ForgeResult run(Item item, ForgeChoice choice, ForgeInfusions.Source infusion, Random random) {
            return ForgeResult.ranOn(item, ItemForging.excise(item, choice.modifier()));
        }
    },
    PERFECT {
        @Override
        public List<ForgeChoice> choices(Item item, ForgeInfusions.Source infusion) {
            return ItemForging.perfectible(item).stream().map(ForgeChoice::modifier).toList();
        }

        @Override
        ForgeResult run(Item item, ForgeChoice choice, ForgeInfusions.Source infusion, Random random) {
            return ForgeResult.ranOn(item, ItemForging.perfect(item, choice.modifier()));
        }
    },
    INFUSE {
        @Override
        public List<ForgeChoice> choices(Item item, ForgeInfusions.Source infusion) {
            return ForgeInfusions.choices(item, infusion);
        }

        @Override
        String refusalReason(Item item, ForgeInfusions.Source infusion) {
            return ForgeInfusions.refusalReason(this, item, infusion);
        }

        @Override
        ForgeResult run(Item item, ForgeChoice choice, ForgeInfusions.Source infusion, Random random) {
            return ForgeResult.ranOn(item, ForgeInfusions.infuse(item, infusion, random));
        }
    },
    BIOME_INFUSE {
        @Override
        public List<ForgeChoice> choices(Item item, ForgeInfusions.Source infusion) {
            return ForgeInfusions.choices(item, infusion);
        }

        @Override
        String refusalReason(Item item, ForgeInfusions.Source infusion) {
            return ForgeInfusions.refusalReason(this, item, infusion);
        }

        @Override
        ForgeResult run(Item item, ForgeChoice choice, ForgeInfusions.Source infusion, Random random) {
            return ForgeResult.ranOn(item, ForgeInfusions.infuse(item, infusion, random));
        }
    },
    TWICE_CORRUPT {
        @Override
        public List<ForgeChoice> choices(Item item, ForgeInfusions.Source infusion) {
            return ItemCorruption.canTwiceCorrupt(item) ? List.of(ForgeChoice.WHOLE_ITEM) : List.of();
        }

        @Override
        UseVerdict corruptionVerdict(Item item) {
            if (!item.corrupted()) {
                return UseVerdict.refused(REFUSAL_PREFIX + "notCorrupted");
            }
            if (item.twiceCorrupted()) {
                return UseVerdict.refused(REFUSAL_PREFIX + "twiceCorrupted");
            }
            return SocketCustody.isInstalled(item) ? UseVerdict.refused(REFUSAL_PREFIX + "installed") : UseVerdict.ALLOW;
        }

        @Override
        ForgeResult run(Item item, ForgeChoice choice, ForgeInfusions.Source infusion, Random random) {
            ItemCorruption.Result result = ItemCorruption.twiceCorrupt(ItemStore.get(), item, random, ItemUnlock.craftableUniques(Global.getSector()));
            return result == null ? null : new ForgeResult(result.item(), result.outcome());
        }
    };

    static final String REFUSAL_PREFIX = "ui.forge.refused.";

    public String id() {
        return EnumKeys.key(this);
    }

    public static ForgeOperation byIdOrNull(String id) {
        return EnumKeys.byId(values(), ForgeOperation::id, id);
    }

    public abstract List<ForgeChoice> choices(Item item, ForgeInfusions.Source infusion);

    public List<ForgeChoice> choices(Item item) {
        return choices(item, ForgeInfusions.Source.NONE);
    }

    abstract ForgeResult run(Item item, ForgeChoice choice, ForgeInfusions.Source infusion, Random random);

    String refusalReason(Item item, ForgeInfusions.Source infusion) {
        return choices(item, infusion).isEmpty() ? id() : null;
    }

    public boolean infuses() {
        return this == INFUSE || this == BIOME_INFUSE;
    }

    public boolean picksAChoice() {
        return !infuses() && this != TWICE_CORRUPT;
    }

    public UseVerdict verdict(Item item) {
        return verdict(item, ForgeInfusions.Source.NONE);
    }

    public UseVerdict verdict(Item item, ForgeInfusions.Source infusion) {
        if (item == null) {
            return UseVerdict.refused(REFUSAL_PREFIX + "loadFirst");
        }
        if (!ItemTypes.takesCraftingItem(item.type())) {
            return UseVerdict.refused(REFUSAL_PREFIX + "itemType");
        }
        if (item.mirrored()) {
            return UseVerdict.refused(REFUSAL_PREFIX + "mirrored");
        }
        if (ItemCrafting.isLockedFromCraftingItem(item.definition())) {
            return UseVerdict.refused(REFUSAL_PREFIX + "uniqueSubroutine");
        }
        UseVerdict corruptionVerdict = corruptionVerdict(item);
        if (!corruptionVerdict.allowed()) {
            return corruptionVerdict;
        }
        String reason = refusalReason(item, infusion);
        return reason == null ? UseVerdict.ALLOW : UseVerdict.refused(REFUSAL_PREFIX + reason);
    }

    UseVerdict corruptionVerdict(Item item) {
        return item.corrupted() ? UseVerdict.refused(REFUSAL_PREFIX + "corrupted") : UseVerdict.ALLOW;
    }

    public boolean apply(Item item, ForgeChoice choice, Random random) {
        return apply(item, choice, ForgeInfusions.Source.NONE, random);
    }

    public boolean apply(Item item, ForgeChoice choice, ForgeInfusions.Source infusion, Random random) {
        return forge(item, choice, infusion, random) != null;
    }

    public ForgeResult forge(Item item, ForgeChoice choice, ForgeInfusions.Source infusion, Random random) {
        if (!verdict(item, infusion).allowed() || choice == null || !choices(item, infusion).contains(choice)) {
            return null;
        }
        return run(item, choice, infusion, random);
    }
}
