package exiledsector.items.weapon;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.charts.StarChartSettings;
import exiledsector.items.BasicItemTypeSupport;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.ItemRarity;

import java.util.List;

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
        return StarChartSettings.enabled() && UnlockedWeaponSpecs.available();
    }

    @Override
    public boolean inGenericPools(ItemDefinition definition) {
        return false;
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
}
