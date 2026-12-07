package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.i18n.BitmapFontGenerator;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.PseudoLocale;
import exiledsector.i18n.RealCatalogue;
import exiledsector.items.crafting.HullItemCraftRefusals;
import exiledsector.items.crafting.InfusedCraft;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.skills.tags.ThemeTagsExtension;
import exiledsector.ui.UiFonts;
import exiledsector.ui.socket.SocketPanelStringKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(ThemeTagsExtension.class)
class LocaleDataTest {

    private static final List<String> SHIPPED_LOCALES = List.of(LocaleChain.ENGLISH, LocaleChain.SIMPLIFIED_CHINESE);
    private static final String FONT_KEY = "meta.font";
    private static final List<String> HULL_ITEM_CRAFT_REFUSALS = List.of("loadFirst", "itemType", "mirrored", "corrupted", "locked",
            "tag", "unique", "inhibited");
    private static final Pattern CHAR_ID = Pattern.compile("^char id=(\\d+) ", Pattern.MULTILINE);
    private static final Pattern GLYPH_BOX = Pattern.compile("^char id=\\d+\\s+x=\\d+\\s+y=(\\d+)\\s+width=\\d+\\s+height=(\\d+)", Pattern.MULTILINE);
    private static final Pattern LINE_HEIGHT = Pattern.compile("^common lineHeight=(\\d+) ", Pattern.MULTILINE);
    private static final int MAX_ATLAS_SIZE = 4096;
    private static final int ATLAS_WIDTH_FIELD = 31;
    private static final int ATLAS_HEIGHT_FIELD = 33;
    private static final int PAGES_FIELD = 35;
    private static final int PAGE_FILE_FIELD = 50;

    @Test
    void everyKeyTheCodeBuildsExistsInEveryShippedLocale() {
        List<String> builtKeys = new ArrayList<>(SocketPanelStringKeys.builtKeys());
        for (InfusedCraft craft : InfusedCraft.values()) {
            builtKeys.add("ui.infusedCraft." + craft.id() + ".name");
            builtKeys.add("ui.infusedCraft." + craft.id() + ".description");
            builtKeys.add(HullItemCraftRefusals.PREFIX + craft.id());
        }
        HULL_ITEM_CRAFT_REFUSALS.forEach(reason -> builtKeys.add(HullItemCraftRefusals.PREFIX + reason));
        ThemeTags.ids().forEach(tag -> builtKeys.add("tag." + tag));
        List<String> violations = new ArrayList<>();
        for (String locale : SHIPPED_LOCALES) {
            Map<String, String> catalogue = RealCatalogue.entries(locale);
            builtKeys.stream().filter(key -> !catalogue.containsKey(key)).forEach(key -> violations.add(locale + ": " + key));
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void englishAndThePseudoLocaleLeaveTheFontToTheCodeDefaults() {
        List<String> violations = new ArrayList<>();
        for (String locale : List.of(LocaleChain.ENGLISH, PseudoLocale.LOCALE)) {
            if (RealCatalogue.of(locale).has(FONT_KEY)) {
                violations.add(locale);
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theChineseFontIsASinglePageAtlasLazyLibCanLoad() throws IOException {
        Path fnt = chineseFont();
        List<String> metadata = metadata(fnt);
        List<String> violations = new ArrayList<>();
        if (metadata.size() != BitmapFontGenerator.LAZYFONT_METADATA_LENGTH) {
            violations.add("header has " + metadata.size() + " fields");
        } else {
            if (!"1".equals(metadata.get(PAGES_FIELD))) {
                violations.add("pages=" + metadata.get(PAGES_FIELD));
            }
            if (Integer.parseInt(metadata.get(ATLAS_WIDTH_FIELD)) > MAX_ATLAS_SIZE || Integer.parseInt(metadata.get(ATLAS_HEIGHT_FIELD)) > MAX_ATLAS_SIZE) {
                violations.add("atlas is larger than " + MAX_ATLAS_SIZE);
            }
            if (!Files.isRegularFile(fnt.resolveSibling(metadata.get(PAGE_FILE_FIELD).replace("\"", "")))) {
                violations.add("no atlas image " + metadata.get(PAGE_FILE_FIELD));
            }
        }
        if (!Files.isRegularFile(fnt.resolveSibling("OFL.txt"))) {
            violations.add("no font licence");
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theChineseAtlasIsNoTallerThanItsGlyphsNeed() throws IOException {
        Path fnt = chineseFont();
        int atlasHeight = Integer.parseInt(metadata(fnt).get(ATLAS_HEIGHT_FIELD));
        int glyphBottom = 0;
        Matcher glyph = GLYPH_BOX.matcher(Files.readString(fnt, StandardCharsets.UTF_8));
        while (glyph.find()) {
            glyphBottom = Math.max(glyphBottom, Integer.parseInt(glyph.group(1)) + Integer.parseInt(glyph.group(2)));
        }

        assertTrue(glyphBottom > atlasHeight / 2, "glyphs end at y=" + glyphBottom + ", so the " + atlasHeight + " px atlas could be half as tall");
    }

    @Test
    void theChineseFontHasEveryCharacterBothCataloguesAndTheCommonHanziUse() throws IOException {
        Set<Integer> available = new HashSet<>();
        Matcher charId = CHAR_ID.matcher(Files.readString(chineseFont(), StandardCharsets.UTF_8));
        while (charId.find()) {
            available.add(Integer.parseInt(charId.group(1)));
        }
        Set<Integer> needed = new TreeSet<>(BitmapFontGenerator.gb2312LevelOneHanzi());
        for (String locale : SHIPPED_LOCALES) {
            for (String value : RealCatalogue.entries(locale).values()) {
                value.codePoints().filter(codePoint -> !Character.isISOControl(codePoint)).forEach(needed::add);
            }
        }
        needed.removeAll(available);
        StringBuilder missing = new StringBuilder();
        needed.forEach(missing::appendCodePoint);

        assertEquals("", missing.toString(), "Regenerate the atlas with BitmapFontGenerator; missing characters");
    }

    @Test
    void chineseTitlesDrawAtTheAtlasNativeSize() throws IOException {
        Matcher lineHeight = LINE_HEIGHT.matcher(Files.readString(chineseFont(), StandardCharsets.UTF_8));
        String atlasLineHeight = lineHeight.find() ? lineHeight.group(1) : "missing";

        assertEquals(String.valueOf((int) UiFonts.TITLE.size()), atlasLineHeight, "LazyFont scales text by font size / line height");
    }

    private static Path chineseFont() {
        return ProjectFiles.gameFile(RealCatalogue.entries(LocaleChain.SIMPLIFIED_CHINESE).get(FONT_KEY));
    }

    private static List<String> metadata(Path fnt) throws IOException {
        List<String> lines = Files.readAllLines(fnt, StandardCharsets.UTF_8);
        return List.of(BitmapFontGenerator.LAZYFONT_SPLIT.split(lines.get(0) + " " + lines.get(1) + " " + lines.get(2)));
    }
}
