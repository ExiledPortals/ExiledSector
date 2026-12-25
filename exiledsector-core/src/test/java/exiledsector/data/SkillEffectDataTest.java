package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.i18n.HeadlessGameText;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.skills.skilleffect.EffectAliases;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectNames;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.aura.Aura;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillEffectDataTest {

    private static final String SKILL_TYPES_FILE = "data/skilltrees/skill_types.json";
    private static final String EFFECT_KEY = "effect";
    private static final String INTEGRATED_KEY = "integrated";
    private static final Pattern MULT_NAME = Pattern.compile("_MULT(_|$)");
    private static final Pattern PERCENT_NAME = Pattern.compile("_PERCENT(_|$)");
    private static final Pattern ADDITIVE_WORDING = Pattern.compile("\\d%\\s+(increased|reduced)\\b");
    private static final Set<String> PERCENT_REDUCTIONS_THAT_MUST_BE_LESS = Set.of("EMP_DAMAGE_TAKEN_PERCENT", "DAMAGE_TAKEN_PERCENT");
    private static final Pattern MULTIPLICATIVE_WORDING = Pattern.compile("\\d%\\s+(more|less)\\b");
    private static final Set<String> POSITIVE_IS_A_REDUCTION = Set.of("ESCORT_SHIELD_AND_ARMOR_DAMAGE_TAKEN_MULT",
            "FLEET_BOMBARD_COST_REDUCTION_FLAT", "SURVEY_COST_REDUCTION_HEAVY_MACHINERY", "SURVEY_COST_REDUCTION_SUPPLIES",
            "SENSOR_PROFILE_PERCENT_PER_SHROUDED_SHIP", "TRANSPONDER_OFF_SENSOR_PROFILE_PERCENT");

    @Test
    void everyEffectAliasLeadsInOneHopFromARetiredNameToTheRegisteredEffectOrIsRetired() throws Exception {
        Set<String> registered = SkillEffectNames.all();
        JSONArray rows = ProjectFiles.csvRows(EffectAliases.dataPath());
        TestCsv.load("alias", EffectAliases.dataPath(), rows, EffectAliases::load);
        List<String> violations = new ArrayList<>();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            String alias = row.optString("alias").trim();
            String effect = row.optString(EFFECT_KEY).trim();
            if (registered.contains(alias)) {
                violations.add(alias + " is still a registered effect");
            } else if (effect.isEmpty()) {
                if (!EffectAliases.isRetired(alias)) {
                    violations.add(alias + " has no effect but does not load as retired");
                }
            } else if (!registered.contains(effect)) {
                violations.add(alias + " -> " + effect + " is not a registered effect");
            } else if (SkillEffect.byName(alias) != SkillEffect.byName(effect)) {
                violations.add(alias + " does not load as " + effect);
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyEffectSuffixMatchesItsStatModeAndTooltipWording() throws Exception {
        List<String> violations = new ArrayList<>();
        try (HeadlessGameText ignored = HeadlessGameText.install(() -> true)) {
            for (String name : new TreeSet<>(SkillEffectNames.all())) {
                SkillEffect effect = SkillEffect.byName(name);
                StatMode mode = effect.statMode();
                if (name.endsWith("_MULT") && mode != null && mode != StatMode.MULT) {
                    violations.add(name + " is named a multiplier but stacks as " + mode);
                }
                if (name.endsWith("_PERCENT") && mode == StatMode.MULT) {
                    violations.add(name + " is named a percent but stacks as a multiplier");
                }
                StyledText description = effect.description(10f);
                String text = description == null ? "" : description.plain();
                if (MULT_NAME.matcher(name).find() && ADDITIVE_WORDING.matcher(text).find()) {
                    violations.add(name + " says increased/reduced, so it should end in _PERCENT: " + text);
                } else if (PERCENT_NAME.matcher(name).find() && MULTIPLICATIVE_WORDING.matcher(text).find()) {
                    violations.add(name + " says more/less, so it should end in _MULT: " + text);
                }
            }
        }

        assertEquals(List.of(), violations, "Name an effect _MULT when it applies as its own multiplier (more/less) and _PERCENT"
                + " when it is summed with the stat's other sources (increased/reduced). See docs/tooltip_wording.md.");
    }

    @Test
    void everyEffectWithInvertedColoursShowsAPositiveMagnitudeAsBad() throws Exception {
        List<String> violations = new ArrayList<>();
        try (HeadlessGameText ignored = HeadlessGameText.install(() -> true)) {
            for (String name : new TreeSet<>(SkillEffectNames.all())) {
                SkillEffect effect = SkillEffect.byName(name);
                if (!effect.invertsDescriptionColours() || POSITIVE_IS_A_REDUCTION.contains(name)) {
                    continue;
                }
                StyledText description = effect.description(10f);
                Style shown = description == null ? null : firstJudgedStyle(description.inverted());
                if (shown == Style.GOOD) {
                    violations.add(name + ": " + description.plain());
                }
            }
        }

        assertEquals(List.of(), violations, "These effects invert their colours, so their strings must colour a positive value"
                + " <good> to show it <bad>.");
    }

    @Test
    void everyEffectInSkillTypesIsRegisteredUnderItsCurrentName() throws Exception {
        Set<String> registered = SkillEffectNames.all();
        Set<String> violations = new TreeSet<>();
        for (JSONObject skillType : skillTypes()) {
            for (String effect : effectNamesIn(skillType)) {
                if (!registered.contains(effect)) {
                    violations.add(skillType.getString("id") + ": " + effect);
                }
            }
        }

        assertEquals(Set.of(), violations);
    }

    @Test
    void everySkillTypeReducingEmpOrAllDamageTakenDoesSoAsALessMultiplier() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject skillType : skillTypes()) {
            collectPercentReductions(skillType.getString("id"), skillType, violations);
        }

        assertEquals(List.of(), violations, "EMP and all damage taken reductions use EMP_DAMAGE_TAKEN_MULT and DAMAGE_TAKEN_MULT, so they compound and never"
                + " reach 100%");
    }

    @Test
    void integratingANodeNeverAddsAReservingAura() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject skillType : skillTypes()) {
            JSONObject integrated = skillType.optJSONObject(INTEGRATED_KEY);
            if (integrated == null) {
                continue;
            }
            JSONObject baseSkillType = new JSONObject(skillType.toString());
            baseSkillType.remove(INTEGRATED_KEY);
            Set<Aura> added = reservingAurasIn(integrated);
            added.removeAll(reservingAurasIn(baseSkillType));
            if (!added.isEmpty()) {
                violations.add(skillType.getString("id") + " " + added);
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void aNodeMatchingAHullModCarriesNoReservingAura() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject skillType : skillTypes()) {
            boolean matchesHullMod = skillType.has("vanillaHullMod") || skillType.optJSONArray("phantomHullMods") != null;
            if (matchesHullMod && !reservingAurasIn(skillType).isEmpty()) {
                violations.add(skillType.getString("id"));
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyReservingAuraAndNoOtherLoadsAReservationAboveZero() throws Exception {
        List<String> violations = new ArrayList<>(AuraReservations.register(ProjectFiles.csvRows(AuraReservations.dataPath())));
        for (Aura aura : Aura.values()) {
            if (aura.reserves() != AuraReservations.percentOf(aura) > 0f) {
                violations.add(aura + (aura.reserves() ? " reserves but loads no percent" : " does not reserve but loads a percent"));
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyRefractionFalloffNodeFallsOffByTheShareAWeaponsRefractionLineUses() throws Exception {
        List<String> violations = new ArrayList<>();
        for (JSONObject skillType : skillTypes()) {
            JSONArray effects = skillType.optJSONArray("effects");
            for (int index = 0; effects != null && index < effects.length(); index++) {
                JSONObject effect = effects.getJSONObject(index);
                boolean falloff = OnHitSkillEffect.NON_BEAM_ENERGY_WEAPON_REFRACTION_FALLOFF_MULT.name().equals(effect.getString(EFFECT_KEY));
                if (falloff && (float) effect.getDouble("magnitude") != OnHitSkillEffect.REFRACTION_FALLOFF_PERCENT) {
                    violations.add(skillType.getString("id"));
                }
            }
        }

        assertEquals(List.of(), violations);
    }

    private static List<JSONObject> skillTypes() throws IOException, JSONException {
        JSONArray skillTypes = ProjectFiles.readJson(ProjectFiles.gameFile(SKILL_TYPES_FILE)).getJSONArray("skillTypes");
        List<JSONObject> skillTypeList = new ArrayList<>();
        for (int index = 0; index < skillTypes.length(); index++) {
            skillTypeList.add(skillTypes.getJSONObject(index));
        }
        return skillTypeList;
    }

    private static Set<String> effectNamesIn(Object json) throws JSONException {
        Set<String> names = new TreeSet<>();
        collectEffectNames(json, names);
        return names;
    }

    private static void collectEffectNames(Object json, Set<String> names) throws JSONException {
        if (json instanceof JSONArray array) {
            for (int index = 0; index < array.length(); index++) {
                collectEffectNames(array.get(index), names);
            }
        } else if (json instanceof JSONObject object) {
            if (object.opt(EFFECT_KEY) instanceof String effectName) {
                names.add(effectName);
            }
            String[] keys = JSONObject.getNames(object);
            for (String key : keys == null ? new String[0] : keys) {
                collectEffectNames(object.get(key), names);
            }
        }
    }

    private static void collectPercentReductions(String skillTypeId, Object json, List<String> violations) throws JSONException {
        if (json instanceof JSONArray array) {
            for (int index = 0; index < array.length(); index++) {
                collectPercentReductions(skillTypeId, array.get(index), violations);
            }
        } else if (json instanceof JSONObject object) {
            if (PERCENT_REDUCTIONS_THAT_MUST_BE_LESS.contains(object.optString(EFFECT_KEY)) && object.optDouble("magnitude", 0) < 0) {
                violations.add(skillTypeId + ": " + object);
            }
            String[] keys = JSONObject.getNames(object);
            for (String key : keys == null ? new String[0] : keys) {
                collectPercentReductions(skillTypeId, object.get(key), violations);
            }
        }
    }

    private static Set<Aura> reservingAurasIn(Object json) throws JSONException {
        Set<Aura> auras = EnumSet.noneOf(Aura.class);
        Set<String> registered = SkillEffectNames.all();
        for (String effectName : effectNamesIn(json)) {
            Aura aura = registered.contains(effectName) ? Aura.withMainEffect(SkillEffect.byName(effectName)) : null;
            if (aura != null && aura.reserves()) {
                auras.add(aura);
            }
        }
        return auras;
    }

    private static Style firstJudgedStyle(StyledText text) {
        for (StyledText.Span span : text.spans()) {
            if (span.style() == Style.GOOD || span.style() == Style.BAD) {
                return span.style();
            }
        }
        return null;
    }
}
