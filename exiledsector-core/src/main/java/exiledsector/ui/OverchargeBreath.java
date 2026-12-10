package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import exiledsector.i18n.Style;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.ui.cargo.IconFxClock;
import exiledsector.ui.cargo.ItemAnimationSetting;

import java.awt.Color;
import java.util.stream.IntStream;

public final class OverchargeBreath extends BaseCustomUIPanelPlugin {

    static final float BREATH_SECONDS = 2.4f;
    static final float CALM_DEPTH = 0.5f;
    static final Color GLOW_PEAK = new Color(220, 255, 250);
    static final int GLOW_STEPS = 64;
    private static final float ANCHOR_SIZE = 1f;

    private final LabelAPI label;
    private final Color[] baseColors;
    private final Color[] shownColors;
    private final int[] breathingSpans;
    private final Color[][] breathedSteps;
    private int shownStep = -1;

    private OverchargeBreath(LabelAPI label, Color[] colors, int[] breathingSpans) {
        this.label = label;
        this.baseColors = colors.clone();
        this.shownColors = colors.clone();
        this.breathingSpans = breathingSpans;
        this.breathedSteps = new Color[breathingSpans.length][];
    }

    static void attach(TooltipMakerAPI tooltip, LabelAPI label, VanillaText.Prepared prepared) {
        int[] breathingSpans = overchargedHighlights(prepared.styles());
        if (label == null || breathingSpans.length == 0 || ItemAnimationSetting.mode() == ItemAnimationSetting.Mode.OFF) {
            return;
        }
        UIComponentAPI labelComponent = tooltip.getPrev();
        if (labelComponent == null) {
            return;
        }
        CustomPanelAPI anchor = Global.getSettings().createCustom(ANCHOR_SIZE, ANCHOR_SIZE, new OverchargeBreath(label, prepared.colors(), breathingSpans));
        if (anchor != null) {
            tooltip.addCustomDoNotSetPosition(anchor).getPosition().rightOfTop(labelComponent, -ANCHOR_SIZE);
        }
    }

    static int[] overchargedHighlights(Style[] highlightStyles) {
        return IntStream.range(0, highlightStyles.length).filter(index -> highlightStyles[index] == Style.OVERCHARGED).toArray();
    }

    static float glow(float seconds, ItemAnimationSetting.Mode mode) {
        float depth = mode == ItemAnimationSetting.Mode.CALM ? CALM_DEPTH : 1f;
        return (1f - (float) Math.cos(2.0 * Math.PI * seconds / BREATH_SECONDS)) * 0.5f * depth;
    }

    static Color breathed(Color base, float glow) {
        return new Color(channel(base.getRed(), GLOW_PEAK.getRed(), glow), channel(base.getGreen(), GLOW_PEAK.getGreen(), glow),
                channel(base.getBlue(), GLOW_PEAK.getBlue(), glow), base.getAlpha());
    }

    private static int channel(int from, int to, float fraction) {
        return Math.round(Fade.lerp(from, to, fraction));
    }

    static int glowStep(float glow) {
        return Math.round(Math.max(0f, Math.min(1f, glow)) * GLOW_STEPS);
    }

    @Override
    public void render(float alphaMult) {
        int step = glowStep(glow(IconFxClock.seconds(), ItemAnimationSetting.mode()));
        if (step == shownStep) {
            return;
        }
        shownStep = step;
        for (int span = 0; span < breathingSpans.length; span++) {
            int spanIndex = breathingSpans[span];
            if (spanIndex < shownColors.length) {
                shownColors[spanIndex] = breathedStep(span, spanIndex, step);
            }
        }
        label.setHighlightColors(shownColors);
    }

    private Color breathedStep(int span, int spanIndex, int step) {
        Color[] steps = breathedSteps[span];
        if (steps == null) {
            steps = new Color[GLOW_STEPS + 1];
            breathedSteps[span] = steps;
        }
        if (steps[step] == null) {
            steps[step] = breathed(baseColors[spanIndex], step / (float) GLOW_STEPS);
        }
        return steps[step];
    }
}
