package exiledsector.ui.decoration;

import exiledsector.skills.decoration.Star;
import exiledsector.skills.tags.SkillTags;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class TreeFactionColoursTest {

    @Test
    void factionsTakeTheColourOfTheirVolumesStar() {
        List<Star> stars = List.of(new Star("tritach_star", 0f, 0f, 400f, "star_blue_giant", "#00479e", null, true, SkillTags.treeTags(List.of("tritachyon"))),
                new Star("pirate_star", 0f, 0f, 300f, "star_red_dwarf", null, null, true, SkillTags.treeTags(List.of("pirate"))));
        Map<String, List<String>> factions = Map.of("tritachyon", List.of("tritachyon"), "pirate", List.of("pirates", "pirate_raiders"),
                "hegemony", List.of("hegemony"));
        Map<String, Color> colours = TreeFactionColours.colours(stars, List.of("tritachyon", "pirate", "hegemony"), factions::get,
                type -> "star_red_dwarf".equals(type) ? new Color(255, 80, 60, 128) : null);

        assertEquals(new Color(0x00, 0x47, 0x9e), colours.get("tritachyon"));
        assertEquals(new Color(255, 80, 60), colours.get("pirates"));
        assertEquals(colours.get("pirates"), colours.get("pirate_raiders"));
        assertEquals(255, colours.get("pirates").getAlpha());
        assertFalse(colours.containsKey("hegemony"));
    }

    @Test
    void aVolumeTakesItsFirstKnownFactionsColourBeforeItsStars() {
        List<Star> stars = List.of(new Star("luddic_star", 0f, 0f, 400f, "star_yellow", "#ffcc00", null, true, SkillTags.treeTags(List.of("luddic"))),
                new Star("core_star", 0f, 0f, 400f, "star_white", "#ffffff", null, true, SkillTags.treeTags(List.of("core"))));
        Map<String, List<String>> factions = Map.of("luddic", List.of("luddic_church", "luddic_path"), "core", List.of());
        Map<String, Color> factionColours = Map.of("luddic_path", new Color(10, 200, 20, 100));

        assertEquals(new Color(10, 200, 20), TreeFactionColours.volumeColour("luddic", factions::get, factionColours::get, stars, type -> null));
        assertEquals(Color.WHITE, TreeFactionColours.volumeColour("core", factions::get, factionColours::get, stars, type -> null));
        assertNull(TreeFactionColours.volumeColour("threat", volume -> List.of(), factionColours::get, stars, type -> null));
    }

    @Test
    void theAbyssKeepsItsRedStarOverItsFactionsColour() {
        List<Star> stars = List.of(new Star("abyss_star", 0f, 0f, 400f, "star_yellow", "#ff0032", null, true, SkillTags.treeTags(List.of("abyss"))));
        Map<String, Color> factionColours = Map.of("rat_abyssals", new Color(16, 154, 100));

        assertEquals(new Color(0xff, 0x00, 0x32),
                TreeFactionColours.volumeColour("abyss", volume -> List.of("rat_abyssals"), factionColours::get, stars, type -> null));
    }
}
