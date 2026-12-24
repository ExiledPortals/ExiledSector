package exiledsector.items.blueprint;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.CargoTransferHandlerAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.impl.items.BaseSpecialItemPlugin;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ModSounds;
import exiledsector.i18n.I18n;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemTooltip;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.SkillType;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.CampaignMessages;
import exiledsector.ui.VanillaText;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class NodeBlueprintItemPlugin extends BaseSpecialItemPlugin {

    private static final SpriteCache SPRITES = new SpriteCache(NodeBlueprintItemPlugin.class);
    private static final float SCREEN_BOTTOM_LEFT_X = -23f;
    private static final float SCREEN_BOTTOM_LEFT_Y = -10f;
    private static final float SCREEN_TOP_LEFT_X = -18f;
    private static final float SCREEN_TOP_LEFT_Y = 24f;
    private static final float SCREEN_TOP_RIGHT_X = 24f;
    private static final float SCREEN_TOP_RIGHT_Y = 24f;
    private static final float SCREEN_BOTTOM_RIGHT_X = 23f;
    private static final float SCREEN_BOTTOM_RIGHT_Y = -10f;
    private static final float KNOWN_ALPHA = 0.5f;
    private static final float GLOW_ALPHA = 0.5f;
    private static final float SCHEMATIC_ALPHA = 0.67f;
    private static final String LEARN_SOUND = "ui_acquired_hullmod";
    private static final String SQUARE_ICON_CATEGORY = "exiledSector_node_blueprints";
    private static Set<String> squareIconIds;

    private String blueprintId;

    @Override
    public void init(CargoStackAPI stack) {
        super.init(stack);
        SpecialItemData special = stack.getSpecialDataIfSpecial();
        blueprintId = special == null ? null : special.getData();
    }

    private SkillType nodeType() {
        return blueprintId == null ? null : SkillTree.getType(blueprintId);
    }

    private SpriteAPI blueprintIcon() {
        if (squareIconIds == null) {
            squareIconIds = new HashSet<>(Global.getSettings().getSpriteKeys(SQUARE_ICON_CATEGORY));
        }
        if (squareIconIds.contains(blueprintId)) {
            return SPRITES.sprite(SQUARE_ICON_CATEGORY, blueprintId);
        }
        SkillType nodeType = nodeType();
        return nodeType == null ? null : SPRITES.sprite(nodeType.getIconPath());
    }

    @Override
    public void render(float x, float y, float w, float h, float alphaMult, float glowMult, SpecialItemRendererAPI renderer) {
        SpriteAPI icon = blueprintIcon();
        if (icon == null) {
            return;
        }
        boolean known = NodeBlueprints.isKnown(blueprintId);
        float knownMult = known ? KNOWN_ALPHA : 1f;
        icon.setAlphaMult(alphaMult * knownMult);
        icon.setNormalBlend();
        renderOnScreen(icon);
        if (glowMult > 0f) {
            icon.setAlphaMult(alphaMult * glowMult * GLOW_ALPHA * knownMult);
            icon.setAdditiveBlend();
            renderOnScreen(icon);
        }
        renderer.renderScanlinesWithCorners(SCREEN_BOTTOM_LEFT_X, SCREEN_BOTTOM_LEFT_Y, SCREEN_TOP_LEFT_X, SCREEN_TOP_LEFT_Y,
                SCREEN_TOP_RIGHT_X, SCREEN_TOP_RIGHT_Y, SCREEN_BOTTOM_RIGHT_X, SCREEN_BOTTOM_RIGHT_Y, alphaMult, false);
        if (!known) {
            renderer.renderSchematicWithCorners(icon, null, SCREEN_BOTTOM_LEFT_X, SCREEN_BOTTOM_LEFT_Y, SCREEN_TOP_LEFT_X,
                    SCREEN_TOP_LEFT_Y, SCREEN_TOP_RIGHT_X, SCREEN_TOP_RIGHT_Y, SCREEN_BOTTOM_RIGHT_X, SCREEN_BOTTOM_RIGHT_Y,
                    alphaMult * SCHEMATIC_ALPHA);
        }
    }

    private static void renderOnScreen(SpriteAPI icon) {
        icon.renderWithCorners(SCREEN_BOTTOM_LEFT_X, SCREEN_BOTTOM_LEFT_Y, SCREEN_TOP_LEFT_X, SCREEN_TOP_LEFT_Y,
                SCREEN_TOP_RIGHT_X, SCREEN_TOP_RIGHT_Y, SCREEN_BOTTOM_RIGHT_X, SCREEN_BOTTOM_RIGHT_Y);
    }

    @Override
    public String getName() {
        SkillType nodeType = nodeType();
        if (nodeType == null) {
            return super.getName();
        }
        return I18n.forGameText(() -> Translation.msg("nodeBlueprint.name").arg("node", nodeType.getDisplayName()).text());
    }

    @Override
    public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, CargoTransferHandlerAPI transferHandler, Object stackSource) {
        I18n.forGameText(() -> writeTooltip(tooltip, transferHandler, stackSource));
    }

    private void writeTooltip(TooltipMakerAPI tooltip, CargoTransferHandlerAPI transferHandler, Object stackSource) {
        ItemTooltip.addTitle(tooltip, getName());
        SkillType nodeType = nodeType();
        if (nodeType != null) {
            ItemTooltip.addSection(tooltip, Translation.text("nodeBlueprint.tooltip.effects"), effectLines(nodeType));
        } else if (Global.CODEX_TOOLTIP_MODE) {
            writePossibleNodes(tooltip);
        }
        addCostLabel(tooltip, ItemTooltip.PAD, transferHandler, stackSource);
        if (!SkillTreeSetting.enabled()) {
            VanillaText.addPara(tooltip, Translation.styled("skillTreeSchematic.tooltip.disabled"), ItemTooltip.PAD,
                    Misc.getNegativeHighlightColor());
        } else if (NodeBlueprints.isKnown(blueprintId)) {
            VanillaText.addPara(tooltip, Translation.styled("nodeBlueprint.tooltip.known"), ItemTooltip.PAD, Misc.getGrayColor());
        } else if (nodeType != null || Global.CODEX_TOOLTIP_MODE) {
            VanillaText.addPara(tooltip, Translation.styled("nodeBlueprint.tooltip.learn"), ItemTooltip.PAD,
                    Misc.getPositiveHighlightColor());
        }
    }

    private static void writePossibleNodes(TooltipMakerAPI tooltip) {
        List<StyledText> nodeNames = new ArrayList<>();
        for (String blueprintId : NodeBlueprints.blueprintIds(SkillTree.getAllNodes().values())) {
            SkillType blueprintType = SkillTree.getType(blueprintId);
            if (blueprintType != null) {
                nodeNames.add(StyledText.of(blueprintType.getDisplayName()));
            }
        }
        if (!nodeNames.isEmpty()) {
            ItemTooltip.addSection(tooltip, Translation.text("nodeBlueprint.codex.nodes"), nodeNames);
        }
    }

    private static List<StyledText> effectLines(SkillType nodeType) {
        List<StyledText> lines = new ArrayList<>();
        for (DescriptionLine effectLine : SkillNode.describeEffects(nodeType, null)) {
            lines.add(effectLine.display());
        }
        return lines;
    }

    @Override
    public boolean hasRightClickAction() {
        return nodeType() != null && SkillTreeSetting.enabled();
    }

    @Override
    public boolean shouldRemoveOnRightClickAction() {
        return hasRightClickAction() && !NodeBlueprints.isKnown(blueprintId);
    }

    @Override
    public void performRightClickAction() {
        if (!hasRightClickAction()) {
            return;
        }
        String nodeName = I18n.forGameText(() -> nodeType().getDisplayName());
        if (NodeBlueprints.isKnown(blueprintId)) {
            CampaignMessages.plain(I18n.forGameText(() -> Translation.msg("nodeBlueprint.alreadyKnown").arg("node", nodeName).text()),
                    Misc.getTextColor());
            return;
        }
        NodeBlueprints.learn(blueprintId);
        ModSounds.playUi(LEARN_SOUND);
        CampaignMessages.plain(I18n.forGameText(() -> Translation.msg("nodeBlueprint.learned").arg("node", nodeName).text()),
                Misc.getPositiveHighlightColor());
    }

    @Override
    public String resolveDropParamsToSpecificItemData(String params, Random random) {
        return NodeBlueprints.pickUnknown(random == null ? new Random() : random);
    }
}
