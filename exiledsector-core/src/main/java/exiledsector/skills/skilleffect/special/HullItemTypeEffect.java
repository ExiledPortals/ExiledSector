package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.HullItemType;
import exiledsector.skills.SocketedItemScaling;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class HullItemTypeEffect implements SkillEffect {

    private static final String DESCRIPTION_KEY = "effect.HULL_ITEM_TYPE_EFFECT_PERCENT.";
    private static final List<HullItemTypeEffect> ALL_EFFECTS = Arrays.stream(HullItemType.values()).map(HullItemTypeEffect::new).toList();

    private final HullItemType hullItemType;
    private final String name;
    private final SocketedItemScaling scaling;

    private HullItemTypeEffect(HullItemType hullItemType) {
        this.hullItemType = hullItemType;
        this.name = effectName(hullItemType);
        this.scaling = SocketedItemScaling.ofType(SocketedItemScaling.Scope.EFFECT, hullItemType);
    }

    private static String effectName(HullItemType hullItemType) {
        String typeName = hullItemType.id().toUpperCase(Locale.ROOT);
        return hullItemType.isSection() ? typeName + "_ITEM_EFFECT_PERCENT" : typeName + "_EFFECT_PERCENT";
    }

    public static List<HullItemTypeEffect> all() {
        return ALL_EFFECTS;
    }

    public static HullItemTypeEffect of(HullItemType hullItemType) {
        return ALL_EFFECTS.get(hullItemType.ordinal());
    }

    @Override
    public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
    }

    @Override
    public SocketedItemScaling socketedItemScaling() {
        return scaling;
    }

    @Override
    public StyledText description(float magnitude) {
        return Translation.msg(DESCRIPTION_KEY + (magnitude >= 0 ? "more" : "less"))
                .arg("value", Math.abs(magnitude)).arg("items", hullItemType.pluralName()).styled();
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public String toString() {
        return name;
    }
}
