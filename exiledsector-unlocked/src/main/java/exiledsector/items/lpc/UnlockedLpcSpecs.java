package exiledsector.items.lpc;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.ItemType;
import exiledsector.items.unlocked.GameSpecTable;
import exiledsector.items.unlocked.PrivateSpecFamily;
import exiledsector.items.unlocked.SpecRegistry;
import exiledsector.items.unlocked.UnlockedItemLines;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class UnlockedLpcSpecs {

    public static final String ID_PREFIX = "exiledSector_wing_";
    public static final String MARKER_TAG = "exiledSector_unlocked_lpc";
    static final List<String> HIDING_TAGS = List.of(Tags.WING_NO_DROP, Tags.NO_BP_DROP, Tags.WING_NO_SELL, Tags.HIDE_IN_CODEX,
            Tags.INVISIBLE_IN_CODEX, MARKER_TAG);

    static final PrivateSpecFamily<FighterWingSpecAPI, UnlockedLpc> FAMILY = new PrivateSpecFamily<>(
            new PrivateSpecFamily.Shape<>("l", ID_PREFIX, HIDING_TAGS, ItemType.LPC, UnlockedLpc.class, FighterWingSpecAPI::getId,
                    FighterWingSpecAPI::addTag, UnlockedLpcSpecs::applyRecord, "LPCs"),
            new GameSpecTable<>(FighterWingSpecAPI.class, () -> Global.getSettings().getAllFighterWingSpecs(), FighterWingSpecAPI::getId),
            WingSpecCopier::copy);
    private static final Map<String, WingSpecEdit.WingRange> WING_RANGES_BY_SPEC_ID = new ConcurrentHashMap<>();

    private UnlockedLpcSpecs() {
    }

    static void useRegistry(SpecRegistry<FighterWingSpecAPI> replacement) {
        FAMILY.useRegistry(replacement);
    }

    static void useCopier(PrivateSpecFamily.SpecCopier<FighterWingSpecAPI> replacement) {
        FAMILY.useCopier(replacement);
    }

    public static boolean available() {
        return FAMILY.available();
    }

    public static String newUid() {
        return PrivateSpecFamily.newUid();
    }

    public static String specId(String lpcUid) {
        return FAMILY.specId(lpcUid);
    }

    public static boolean isUnlockedLpcId(String wingId) {
        return FAMILY.isPrivateId(wingId);
    }

    public static String uidOf(String wingId) {
        return FAMILY.uidOf(wingId);
    }

    public static FighterWingSpecAPI baseSpec(String baseWingId) {
        return FAMILY.baseSpec(baseWingId);
    }

    public static FighterWingSpecAPI spec(String lpcUid) {
        return FAMILY.spec(lpcUid);
    }

    public static void registerIndexed() {
        FAMILY.registerIndexed();
    }

    public static FighterWingSpecAPI register(String lpcUid, String baseWingId) {
        return FAMILY.register(lpcUid, baseWingId);
    }

    public static boolean track(UnlockedLpc lpc) {
        return FAMILY.track(lpc);
    }

    public static boolean rebuild(UnlockedLpc lpc) {
        return FAMILY.rebuild(lpc);
    }

    public static void rebuildAll(Collection<Item> items) {
        FAMILY.rebuildAll(items);
    }

    public static String modifiedName(String baseWingName) {
        return I18n.forGameText(() -> Translation.msg("unlockedLpc.name").arg("wing", baseWingName).text());
    }

    private static void applyRecord(UnlockedLpc lpc, FighterWingSpecAPI spec) {
        applyModifiers(lpc, spec);
        PrivateFighters.name(spec, baseSpec(lpc.baseWingId()), lpc.displayName().title());
    }

    static void applyModifiers(UnlockedLpc lpc, FighterWingSpecAPI spec) {
        WingSpecEdit edit = new WingSpecEdit(spec);
        for (UnlockedItemLines.Line line : UnlockedItemLines.of(lpc)) {
            if (line.effect() instanceof UnlockedLpcModifier modifier) {
                modifier.applyTo(edit, line.value());
            }
        }
        WingSpecEdit.WingRange wingRange = edit.range();
        spec.setRange(wingRange.baseRange());
        WING_RANGES_BY_SPEC_ID.put(spec.getId(), wingRange);
    }

    public static WingSpecEdit.WingRange wingRange(String wingId) {
        return wingId == null ? WingSpecEdit.WingRange.NONE : WING_RANGES_BY_SPEC_ID.getOrDefault(wingId, WingSpecEdit.WingRange.NONE);
    }
}
