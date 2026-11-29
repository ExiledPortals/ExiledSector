package exiledsector.ui.anchor;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.loot.LootTaken;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.ui.SierraLines;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.BooleanSupplier;

public final class ExiledSectorSierraTinker extends BaseCommandPlugin {

    public static final String ANCHOR_ID = "wormhole_anchor_melodic";
    static final String GIVE = "give";
    static final String NEXT = "next";
    static final String PLEDGE = "pledge";
    static final String VOW = "vow";
    static final String RAPHAEL = "raphael";
    static final String MUSING = "musing";
    static final List<String> TOPICS = List.of(PLEDGE, VOW, RAPHAEL, MUSING);
    static final String GIVEN_FLAG_PREFIX = "$exiledSector_sierraTinkered";
    static final String VOW_HULL_ID = "sotf_vow";
    static final String RAPHAEL_HULL_ID = "rat_raphael";
    static final String DAYS_WITH_SIERRA_KEY = "$sotf_timeWithSierra";
    static final float MUSING_DAYS_WITH_SIERRA = 120f;
    private final Random random;
    private final BooleanSupplier melodicEnabled;

    public ExiledSectorSierraTinker() {
        this(new Random(), SecretsOfTheFrontierCompat.TARGET::isEnabled);
    }

    ExiledSectorSierraTinker(Random random, BooleanSupplier melodicEnabled) {
        this.random = random;
        this.melodicEnabled = melodicEnabled;
    }

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        if (!available()) {
            return false;
        }
        if (params == null || params.size() < 2) {
            return false;
        }
        String action = params.get(0).getString(memoryMap);
        String topic = params.get(1).getString(memoryMap);
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (!TOPICS.contains(topic) || playerFleet == null) {
            return false;
        }
        MemoryAPI sectorMemory = Global.getSector().getMemoryWithoutUpdate();
        if (NEXT.equals(action)) {
            return topic.equals(nextTopic(sectorMemory, playerFleet));
        }
        if (dialog == null || !GIVE.equals(action)) {
            return false;
        }
        sectorMemory.set(givenFlag(topic), true);
        SierraLines.add(dialog.getTextPanel(),Translation.gameText("socketable.anchor.sierra." + topic));
        give(dialog.getTextPanel(), playerFleet);
        return true;
    }

    static String nextTopic(MemoryAPI sectorMemory, CampaignFleetAPI playerFleet) {
        for (String topic : TOPICS) {
            if (!sectorMemory.getBoolean(givenFlag(topic)) && due(topic, sectorMemory, playerFleet)) {
                return topic;
            }
        }
        return null;
    }

    static String givenFlag(String topic) {
        return GIVEN_FLAG_PREFIX + Character.toUpperCase(topic.charAt(0)) + topic.substring(1);
    }

    private static boolean due(String topic, MemoryAPI sectorMemory, CampaignFleetAPI playerFleet) {
        return switch (topic) {
            case VOW -> hasBaseHull(playerFleet, VOW_HULL_ID);
            case RAPHAEL -> hasBaseHull(playerFleet, RAPHAEL_HULL_ID);
            case MUSING -> sectorMemory.getFloat(DAYS_WITH_SIERRA_KEY) >= MUSING_DAYS_WITH_SIERRA;
            default -> true;
        };
    }

    private static boolean hasBaseHull(CampaignFleetAPI playerFleet, String baseHullId) {
        if (playerFleet.getFleetData() == null) {
            return false;
        }
        for (FleetMemberAPI member : playerFleet.getFleetData().getMembersListCopy()) {
            if (member.getHullSpec() != null && baseHullId.equals(member.getHullSpec().getBaseHullId())) {
                return true;
            }
        }
        return false;
    }

    boolean available() {
        ItemDefinition anchor = ItemDefinitions.get(ANCHOR_ID);
        return anchor != null && SkillTreeSetting.enabled() && melodicEnabled.getAsBoolean() && WormholeAnchorDefinitions.volumeActive(ANCHOR_ID);
    }

    private void give(TextPanelAPI text, CampaignFleetAPI playerFleet) {
        ItemData given = ItemData.rolled(ItemDefinitions.get(ANCHOR_ID), random.nextLong());
        SpecialItemData special = given.toSpecialItem();
        playerFleet.getCargo().addSpecial(special, 1f);
        AddRemoveCommodity.addItemGainText(special, 1, text);
        WormholeAnchorDefinitions.recordFound(List.of(given), Global.getSector(), "given by Sierra");
        LootTaken.report();
    }
}
