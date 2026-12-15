package exiledsector.items.schematic;

import com.fs.starfarer.api.campaign.SpecialItemData;
import exiledsector.data.EnumKeys;
import exiledsector.data.WeightedPick;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemStore;
import exiledsector.items.modifier.ItemRarity;

import java.awt.Color;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

public enum RefitSchematic implements ShipSchematic {

    SCRAPPED(2, 1000, 61f, new Color(170, 170, 170)),
    STANDARD(3, 2000, 28f, ItemRarity.COMMON.color()),
    MILITARY(4, 3000, 10f, ItemRarity.RARE.color()),
    DOMAIN(5, 4000, 1f, ItemRarity.UNIQUE.color());

    public static final int CRAFTING_COST = 25;
    public static final String ITEM_ID = "exiledSector_refit_schematic";
    public static final ItemStore.StackAbsorber STACK_ABSORBER = ItemStore.StackAbsorber.counting(RefitSchematic::of, ItemStore::addSchematics);
    private static final String ICON_FOLDER = "graphics/exiledSector/items/schematics/refit_schematic_";
    private static final List<RefitSchematic> TIERS = List.of(values());
    private static final AtomicReference<BooleanSupplier> DROPS_ALLOWED = new AtomicReference<>(() -> true);

    private final int points;
    private final int price;
    private final float dropWeight;
    private final Color color;

    RefitSchematic(int points, int price, float dropWeight, Color color) {
        this.points = points;
        this.price = price;
        this.dropWeight = dropWeight;
        this.color = color;
    }

    public static RefitSchematic parse(String encoded) {
        return EnumKeys.parse(RefitSchematic.class, encoded);
    }

    public static RefitSchematic of(SpecialItemData special) {
        return special != null && ITEM_ID.equals(special.getId()) ? parse(special.getData()) : null;
    }

    public static RefitSchematic roll(Random random) {
        return WeightedPick.pick(TIERS, RefitSchematic::dropWeight, random);
    }

    public static void dropOnlyWhen(BooleanSupplier dropsAllowed) {
        DROPS_ALLOWED.set(dropsAllowed == null ? () -> true : dropsAllowed);
    }

    public static boolean dropsAllowed() {
        return DROPS_ALLOWED.get().getAsBoolean();
    }

    public int points() {
        return points;
    }

    public int price() {
        return price;
    }

    public float dropWeight() {
        return dropWeight;
    }

    public RefitSchematic craftedFrom() {
        return switch (this) {
            case STANDARD -> SCRAPPED;
            case MILITARY -> STANDARD;
            case SCRAPPED, DOMAIN -> null;
        };
    }

    public Color color() {
        return color;
    }

    public String key() {
        return EnumKeys.key(this);
    }

    public String encode() {
        return name();
    }

    @Override
    public SpecialItemData toSpecialItem() {
        return new SpecialItemData(ITEM_ID, encode());
    }

    public String iconPath() {
        return ICON_FOLDER + key() + ".png";
    }

    @Override
    public String displayName() {
        return switch (this) {
            case SCRAPPED -> Translation.text("schematic.scrapped.name");
            case STANDARD -> Translation.text("schematic.standard.name");
            case MILITARY -> Translation.text("schematic.military.name");
            case DOMAIN -> Translation.text("schematic.domain.name");
        };
    }

    public String pluralName() {
        return Translation.text("schematic." + key() + ".plural");
    }
}
