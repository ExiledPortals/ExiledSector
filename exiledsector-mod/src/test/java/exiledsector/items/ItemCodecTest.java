package exiledsector.items;

import exiledsector.TestCsv;
import exiledsector.items.modifier.ModifierFlags;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.FrozenName;
import exiledsector.skills.skilleffect.EffectAliases;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ItemCodecTest {

    private static final String PREFIXES = "FIGHTER_ARMOR_PERCENT:10:15; FLUX_DISSIPATION_MULT:4:6";
    private static final String SUFFIXES = "ARMOR_PERCENT:-1:1; HULL_MULT:0:6";

    private static final List<RolledModifier> COMMON = List.of(prefix("FIGHTER_ARMOR_PERCENT", 12f), suffix("HULL_MULT", 5f));
    private static final List<RolledModifier> RARE = List.of(prefix("FIGHTER_ARMOR_PERCENT", 12f), prefix("FLUX_DISSIPATION_MULT", 5.5f),
            suffix("ARMOR_PERCENT", -0.25f), suffix("HULL_MULT", 0.0001f));
    private static final List<RolledModifier> HYBRID = List.of(new RolledModifier("plated_frame", ModifierSlot.PREFIX,
            List.of(new RolledLine("ARMOR_PERCENT", 5f), new RolledLine("HULL_MULT", 3f))), suffix("HULL_MULT", 5f));

    private static final String COMMON_TEXT = "P=FIGHTER_ARMOR_PERCENT:12;S=HULL_MULT:5";

    private static final ItemData COMMON_ITEM =
            new ItemData("sub", 42L, COMMON, new FrozenName("FIGHTER_ARMOR_PERCENT", "HULL_MULT", null, null));
    private static final ItemData RARE_ITEM = new ItemData("sub", 42L, RARE, new FrozenName(null, null, "Askonia", "Doctrine"));
    private static final ItemData PRODUCT_ITEM =
            new ItemData("gadget", -9L, RARE, FrozenName.product("Sunny", "Brand", "Pal", "X-7"));
    private static final ItemData UNIQUE_ITEM = new ItemData("relic", 3L, COMMON, FrozenName.NONE);
    private static final ItemData HYBRID_ITEM = new ItemData("sub", 11L, HYBRID, new FrozenName("plated_frame", "HULL_MULT", null, null));
    private static final ItemData ASSEMBLED_ITEM =
            new ItemData("sub", 8L, List.of(), new FrozenName(null, null, "Sunny Pal", null));
    private static final ItemData UNNAMED_ITEM = new ItemData("removed", 9L, COMMON, null);

    private static final String COMMON_CARGO =
            "{\"np\":\"FIGHTER_ARMOR_PERCENT\",\"s\":42,\"d\":\"sub\",\"e\":\"" + COMMON_TEXT + "\",\"ns\":\"HULL_MULT\",\"n\":true}";

    @BeforeEach
    void registerDefinitions() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(HullItemRows.row("sub", "bridge", PREFIXES, SUFFIXES))
                .put(HullItemRows.row("gadget", "bridge", PREFIXES, SUFFIXES))
                .put(HullItemRows.row("relic", "bridge", PREFIXES, SUFFIXES)));
    }

    private static RolledModifier prefix(String effectName, float magnitude) {
        return RolledModifier.single(ModifierSlot.PREFIX, new RolledLine(effectName, magnitude));
    }

    private static RolledModifier suffix(String effectName, float magnitude) {
        return RolledModifier.single(ModifierSlot.SUFFIX, new RolledLine(effectName, magnitude));
    }

    @Test
    void everyFlagCombinationInTheSavedEncodingDecodesAndIsWrittenBackUnchanged() {
        Map<String, ModifierFlags> flagsBySavedCode = Map.of(
                "", new ModifierFlags(false, false, false, false),
                "i", new ModifierFlags(true, false, false, false),
                "o", new ModifierFlags(false, true, false, false),
                "w", new ModifierFlags(false, false, true, false),
                "io", new ModifierFlags(true, true, false, false),
                "iw", new ModifierFlags(true, false, true, false),
                "ow", new ModifierFlags(false, true, true, false),
                "iow", new ModifierFlags(true, true, true, false),
                "g", new ModifierFlags(false, false, false, true),
                "iowg", new ModifierFlags(true, true, true, true));

        flagsBySavedCode.forEach((savedCode, expectedFlags) -> {
            String saved = "P" + savedCode + "=plated_frame=ARMOR_PERCENT:5+HULL_MULT:3;S" + savedCode + "=HULL_MULT:5";

            List<RolledModifier> decoded = ItemCodec.decodeModifiers(saved, "sub");

            assertEquals(List.of(expectedFlags, expectedFlags), decoded.stream().map(RolledModifier::flags).toList(), savedCode);
            assertEquals(saved, ItemCodec.modifiers(decoded), savedCode);
        });
        assertEquals(List.of(prefix("FIGHTER_ARMOR_PERCENT", 12f)), ItemCodec.decodeModifiers("Px=FIGHTER_ARMOR_PERCENT:12", "sub"));
        assertEquals(List.of(prefix("FIGHTER_ARMOR_PERCENT", 12f)), ItemCodec.decodeModifiers("Pz=FIGHTER_ARMOR_PERCENT:12", "sub"));
        assertNull(ItemCodec.decodeModifiers("=FIGHTER_ARMOR_PERCENT:12", "sub"));
        assertNull(ItemCodec.decodeModifiers("Xw=FIGHTER_ARMOR_PERCENT:12", "sub"));
    }

    @Test
    void everyWrittenFormRoundTripsThroughTheSharedDecoder() {
        for (ItemData item : List.of(COMMON_ITEM, RARE_ITEM, PRODUCT_ITEM, UNIQUE_ITEM, HYBRID_ITEM, ASSEMBLED_ITEM, UNNAMED_ITEM)) {
            assertEquals(item, ItemData.of(item.toSpecialItem()));
        }
        assertEquals(new ItemData("sub", 7L), ItemCodec.decode(ItemCodec.npc("sub", 7L)));
    }

    @Test
    void aSavedItemWithARenamedEffectDecodesToTheCurrentName() throws Exception {
        TestCsv.load("alias", EffectAliases.dataPath(), new JSONArray().put(new JSONObject().put("alias", "OLD_HULL_MULT").put("effect", "HULL_MULT")), EffectAliases::load);
        assertEquals(COMMON_ITEM, ItemCodec.decode(COMMON_CARGO.replace("HULL_MULT", "OLD_HULL_MULT")));
        assertEquals(List.of(suffix("HULL_MULT", 5f)), ItemCodec.decodeModifiers("S=OLD_HULL_MULT=OLD_HULL_MULT:5", "sub"));
    }
}
