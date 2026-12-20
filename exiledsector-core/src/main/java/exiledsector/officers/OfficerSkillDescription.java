package exiledsector.officers;

import com.fs.starfarer.api.characters.CustomSkillDescription;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.ShipSkillEffect;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.ui.SkillTreePanelStyle;
import exiledsector.ui.VanillaText;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public abstract class OfficerSkillDescription implements ShipSkillEffect, CustomSkillDescription {

    private static final int INACTIVE_ALPHA = 155;

    public static final class Base extends OfficerSkillDescription {

        public Base() {
            super(false);
        }
    }

    public static final class Elite extends OfficerSkillDescription {

        public Elite() {
            super(true);
        }
    }

    private final boolean elite;

    private OfficerSkillDescription(boolean elite) {
        this.elite = elite;
    }

    @Override
    public void apply(MutableShipStatsAPI stats, HullSize hullSize, String id, float level) {
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, HullSize hullSize, String id) {
    }

    @Override
    public String getEffectDescription(float level) {
        return null;
    }

    @Override
    public String getEffectPerLevelDescription() {
        return null;
    }

    @Override
    public ScopeDescription getScopeDescription() {
        return ScopeDescription.PILOTED_SHIP;
    }

    @Override
    public boolean hasCustomDescription() {
        return true;
    }

    @Override
    public void createCustomDescription(MutableCharacterStatsAPI stats, SkillSpecAPI skill, TooltipMakerAPI info, float width) {
        if (skill == null) {
            return;
        }
        boolean active = stats != null && stats.getSkillLevel(skill.getId()) >= requiredLevel();
        Color textColor = active ? Misc.getTextColor() : Misc.getGrayColor();
        Function<Style, Color> palette = active ? SkillTreePanelStyle::standardHighlightColor
                : style -> Misc.setAlpha(SkillTreePanelStyle.standardHighlightColor(style), INACTIVE_ALPHA);
        for (StyledText line : lines(skill.getId())) {
            VanillaText.addPara(info, line, 0f, textColor, palette);
        }
    }

    List<StyledText> lines(String skillId) {
        OfficerSkill skill = OfficerSkills.skill(skillId);
        if (skill == null) {
            return List.of();
        }
        List<StyledText> lines = new ArrayList<>();
        I18n.forGameText(() -> {
            for (SkillTypeEffect effect : elite ? skill.eliteEffects() : skill.baseEffects()) {
                lines.add(effect.effect().description(effect.magnitude()));
            }
        });
        return lines;
    }

    private float requiredLevel() {
        return elite ? OfficerSkill.ELITE_LEVEL : 1f;
    }
}
