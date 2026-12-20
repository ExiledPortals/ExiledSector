package exiledsector.items.weapon;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.items.BasicItemTypeSupport;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.crafting.CorruptionOdds;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.unlocked.UnlockedItemsSettings;

import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

public final class UnlockedWeaponSupport extends BasicItemTypeSupport {

    public static final String SAVE_ALIAS = "exiledSector.UnlockedWeapon";
    static final AffixLayout.Limits COMMON_LIMITS = new AffixLayout.Limits(2, 2, 1, List.of(0.5f));
    static final AffixLayout.Limits RARE_LIMITS = new AffixLayout.Limits(4, 4, 2, List.of(0f, 0f, 0.5f));
    public static final UnlockedWeaponSupport INSTANCE = new UnlockedWeaponSupport();

    private UnlockedWeaponSupport() {
        super(ItemType.WEAPON, UnlockedWeapon.class, SAVE_ALIAS, UnlockedWeapon::new, UnlockedWeapon::new);
    }

    @Override
    public boolean available(SectorAPI sector) {
        return UnlockedItemsSettings.enabled() && UnlockedWeaponSpecs.available();
    }

    @Override
    public boolean inGenericPools(ItemDefinition definition) {
        return false;
    }

    @Override
    public boolean takesForgePrograms() {
        return true;
    }

    @Override
    public boolean takesInfusedCrafting(ItemDefinition definition) {
        return true;
    }

    @Override
    public ItemRarity fixedRarity(ItemDefinition definition) {
        return definition != null && UnlockedWeaponDefinitions.RARE_ID.equals(definition.id()) ? ItemRarity.RARE : ItemRarity.COMMON;
    }

    @Override
    public AffixLayout.Limits affixLimits(ItemDefinition definition) {
        return fixedRarity(definition) == ItemRarity.RARE ? RARE_LIMITS : COMMON_LIMITS;
    }

    @Override
    public String installedLineKey() {
        return "unlockedWeapon.storage.mounted";
    }

    @Override
    public String storageChipKey() {
        return "unlockedWeapon.storage.chip";
    }

    @Override
    public CorruptionOdds corruptionOdds(Item item) {
        return CorruptionOdds.shared(CorruptionOutcome.UNLOCKED_WEAPON_OUTCOMES);
    }

    @Override
    public Item becomeRare(ItemStore store, Item item, Random random) {
        return item instanceof UnlockedWeapon weapon ? UnlockedWeaponReforging.becomeRare(store, weapon, random) : null;
    }

    @Override
    public Item becomeUnique(ItemStore store, Item item, Random random, Predicate<ItemDefinition> allowedUniques) {
        return item instanceof UnlockedWeapon weapon ? UnlockedWeaponReforging.becomeUnique(store, weapon, random, allowedUniques) : null;
    }

    @Override
    public boolean metamorphsInto(Item item, ItemDefinition unique) {
        return item instanceof UnlockedWeapon weapon && UnlockedWeaponReforging.sharesBaseWeapon(weapon, unique);
    }
}
