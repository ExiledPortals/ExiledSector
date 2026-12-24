package exiledsector.skills.loader;

import exiledsector.ExiledSector;
import exiledsector.skills.decoration.AbyssSerpent;
import exiledsector.skills.decoration.Decoration;
import exiledsector.skills.decoration.DecorationKind;
import exiledsector.skills.decoration.Decorations;
import exiledsector.skills.decoration.Hypershunt;
import exiledsector.skills.decoration.Orbit;
import exiledsector.skills.decoration.RingBelt;
import exiledsector.skills.decoration.ShroudedMaw;
import exiledsector.skills.decoration.Star;
import exiledsector.skills.decoration.StaticImage;
import exiledsector.skills.decoration.ThreatUnit;
import exiledsector.skills.layout.Rotation;
import exiledsector.skills.layout.TreeTags;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class DecorationLoader {

    static final String SECTION = "decorations";
    static final List<String> RETIRED_SECTIONS = List.of("stars", "staticImages", "ringBelts", "threatUnits");

    private DecorationLoader() {
    }

    public static Decorations parse(JSONObject treeJson, String sourceName, Predicate<String> isVolume) {
        for (String retiredSection : RETIRED_SECTIONS) {
            if (treeJson.has(retiredSection)) {
                Logger.getLogger(DecorationLoader.class).error(ExiledSector.LOG_PREFIX + sourceName + " still has a \"" + retiredSection + "\" list, which is no longer read; move its entries into \""
                        + SECTION + "\" with a kind");
            }
        }
        JSONArray entries = treeJson.optJSONArray(SECTION);
        if (entries == null) {
            return Decorations.NONE;
        }
        List<Decoration> decorations = new ArrayList<>();
        TreeJson.forEachEntry(entries, "decoration", sourceName, decorationJson -> {
            Decoration decoration = parseDecoration(decorationJson, isVolume);
            if (decoration != null) {
                decorations.add(decoration);
            }
        });
        return new Decorations(decorations);
    }

    static Decoration parseDecoration(JSONObject decorationJson, Predicate<String> isVolume) throws JSONException {
        String kindKey = decorationJson.getString("kind");
        DecorationKind kind = DecorationKind.byDataKey(kindKey);
        if (kind == null) {
            throw new JSONException("unknown kind \"" + kindKey + "\"");
        }
        return switch (kind) {
            case STAR -> parseStar(decorationJson, isVolume);
            case IMAGE -> parseImage(decorationJson, isVolume);
            case RING_BELT -> parseRingBelt(decorationJson, isVolume);
            case THREAT_UNIT -> parseThreatUnit(decorationJson, isVolume);
            case SERPENT -> parseSerpent(decorationJson, isVolume);
            case SHROUDED_MAW -> parseShroudedMaw(decorationJson, isVolume);
            case HYPERSHUNT -> parseHypershunt(decorationJson, isVolume);
        };
    }

    private static TreeTags tags(JSONObject decorationJson, Predicate<String> isVolume) throws JSONException {
        return TreeTags.of(TreeJson.stringList(decorationJson.optJSONArray("tags")), isVolume);
    }

    private static Rotation rotation(JSONObject decorationJson) {
        return new Rotation(TreeJson.floatOr(decorationJson, "rotation", 0f), TreeJson.floatOr(decorationJson, "rotationSpeed", 0f));
    }

    static Star parseStar(JSONObject starJson, Predicate<String> isVolume) throws JSONException {
        String overlayPath = starJson.optString("overlayPath", null);
        Star.Overlay overlay = overlayPath == null || overlayPath.isEmpty() ? null
                : new Star.Overlay(overlayPath, TreeJson.floatOr(starJson, "overlaySize", 1f), TreeJson.floatOr(starJson, "overlayAlpha", 1f),
                        starJson.optString("overlayColor", null));
        return new Star(
                starJson.getString("id"),
                TreeJson.floatOf(starJson, "x"),
                TreeJson.floatOf(starJson, "y"),
                TreeJson.floatOf(starJson, "radius"),
                starJson.optString("starType", "star_yellow"),
                starJson.optString("color", null),
                overlay,
                !starJson.optBoolean("noAurora", false),
                tags(starJson, isVolume));
    }

    static StaticImage parseImage(JSONObject imageJson, Predicate<String> isVolume) throws JSONException {
        return new StaticImage(
                imageJson.getString("id"),
                TreeJson.floatOf(imageJson, "x"),
                TreeJson.floatOf(imageJson, "y"),
                new StaticImage.Shape(TreeJson.floatOf(imageJson, "width"), TreeJson.floatOf(imageJson, "height"), imageJson.getString("imagePath"),
                        rotation(imageJson)),
                new StaticImage.Depth(imageJson.optBoolean("behindStars", false), TreeJson.floatOr(imageJson, "parallax", 1f)),
                tags(imageJson, isVolume));
    }

    static RingBelt parseRingBelt(JSONObject beltJson, Predicate<String> isVolume) throws JSONException {
        return new RingBelt(
                beltJson.getString("id"),
                TreeJson.floatOf(beltJson, "x"),
                TreeJson.floatOf(beltJson, "y"),
                new RingBelt.Shape(TreeJson.floatOf(beltJson, "innerRadius"), TreeJson.floatOf(beltJson, "outerRadius"), beltJson.getString("ringArtPath"),
                        rotation(beltJson)),
                tags(beltJson, isVolume));
    }

    static ThreatUnit parseThreatUnit(JSONObject unitJson, Predicate<String> isVolume) throws JSONException {
        return new ThreatUnit(
                unitJson.getString("id"),
                TreeJson.floatOf(unitJson, "x"),
                TreeJson.floatOf(unitJson, "y"),
                unitJson.optString("unitType", ThreatUnit.FABRICATOR),
                TreeJson.floatOf(unitJson, "length"),
                TreeJson.floatOr(unitJson, "rotation", 0f),
                tags(unitJson, isVolume));
    }

    static AbyssSerpent parseSerpent(JSONObject serpentJson, Predicate<String> isVolume) throws JSONException {
        return new AbyssSerpent(
                serpentJson.getString("id"),
                TreeJson.floatOf(serpentJson, "x"),
                TreeJson.floatOf(serpentJson, "y"),
                parseOrbit(serpentJson, true),
                new AbyssSerpent.Wobble(TreeJson.floatOr(serpentJson, "wobble", 0f), serpentJson.optInt("wobbleWaves", 0),
                        TreeJson.floatOr(serpentJson, "wobblePhase", 0f)),
                tags(serpentJson, isVolume));
    }

    static Orbit parseOrbit(JSONObject orbitingJson, boolean defaultClockwise) throws JSONException {
        return new Orbit(TreeJson.floatOf(orbitingJson, "orbitRadius"), TreeJson.floatOf(orbitingJson, "orbitSeconds"),
                orbitingJson.optBoolean("clockwise", defaultClockwise), TreeJson.floatOr(orbitingJson, "startAngle", 0f));
    }

    static ShroudedMaw parseShroudedMaw(JSONObject mawJson, Predicate<String> isVolume) throws JSONException {
        return new ShroudedMaw(
                mawJson.getString("id"),
                TreeJson.floatOf(mawJson, "x"),
                TreeJson.floatOf(mawJson, "y"),
                TreeJson.floatOf(mawJson, "length"),
                TreeJson.floatOr(mawJson, "rotation", 0f),
                tags(mawJson, isVolume));
    }

    static Hypershunt parseHypershunt(JSONObject hypershuntJson, Predicate<String> isVolume) throws JSONException {
        return new Hypershunt(
                hypershuntJson.getString("id"),
                TreeJson.floatOf(hypershuntJson, "x"),
                TreeJson.floatOf(hypershuntJson, "y"),
                parseOrbit(hypershuntJson, false),
                TreeJson.floatOf(hypershuntJson, "size"),
                tags(hypershuntJson, isVolume));
    }
}
