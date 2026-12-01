package exiledsector.ui.decoration;

import com.fs.starfarer.api.campaign.PlanetSpecAPI;
import exiledsector.PlanetSpecs;
import exiledsector.skills.SkillTree;
import exiledsector.skills.decoration.Star;
import exiledsector.skills.tags.SkillTags;
import exiledsector.ui.node.DoctrineColors;
import exiledsector.ui.util.ColorUtil;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class TreeFactionColours {

    private TreeFactionColours() {
    }

    public static void publish() {
        FactionStarColours.register(colours(SkillTree.getDecorations().stars(), TreeFleetFactions.volumes(), TreeFleetFactions::factionsIn,
                TreeFactionColours::coronaColour));
    }

    public static Color volumeColour(String volume) {
        return volumeColour(volume, TreeFleetFactions::factionsIn, DoctrineColors::forFaction, SkillTree.getDecorations().stars(),
                TreeFactionColours::coronaColour);
    }

    static Color volumeColour(String volume, Function<String, List<String>> factionsIn, Function<String, Color> factionColour, List<Star> stars,
                              Function<String, Color> starTypeColour) {
        Color star = starColour(stars, volume, starTypeColour);
        if (star != null && SkillTags.ABYSSAL_VOLUMES.contains(volume)) {
            return star;
        }
        for (String factionId : factionsIn.apply(volume)) {
            Color colour = factionColour.apply(factionId);
            if (colour != null) {
                return opaque(colour);
            }
        }
        return star;
    }

    private static Color coronaColour(String starType) {
        PlanetSpecAPI spec = PlanetSpecs.byType(starType);
        return spec != null && spec.isStar() ? spec.getCoronaColor() : null;
    }

    static Map<String, Color> colours(List<Star> stars, List<String> volumes, Function<String, List<String>> factionsIn,
                                      Function<String, Color> starTypeColour) {
        Map<String, Color> colours = new HashMap<>();
        for (String volume : volumes) {
            Color colour = starColour(stars, volume, starTypeColour);
            if (colour == null) {
                continue;
            }
            for (String factionId : factionsIn.apply(volume)) {
                colours.putIfAbsent(factionId, colour);
            }
        }
        return colours;
    }

    private static Color starColour(List<Star> stars, String volume, Function<String, Color> starTypeColour) {
        Star star = stars.stream().filter(candidate -> volume.equals(candidate.getVolume())).findFirst().orElse(null);
        Color colour = star == null ? null : ColorUtil.parseHexColor(star.getColor(), starTypeColour.apply(star.getStarType()));
        return colour == null ? null : opaque(colour);
    }

    private static Color opaque(Color colour) {
        return new Color(colour.getRed(), colour.getGreen(), colour.getBlue());
    }
}
