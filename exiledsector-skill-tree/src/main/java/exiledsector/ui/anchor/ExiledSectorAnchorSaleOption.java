package exiledsector.ui.anchor;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.RepLevel;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.impl.campaign.rulecmd.FireAll;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemType;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.items.drop.FactionFleetDrops;
import exiledsector.loot.LootTaken;
import exiledsector.skills.SkillTreeSetting;

import java.util.List;
import java.util.Map;
import java.util.Random;

public final class ExiledSectorAnchorSaleOption extends BaseCommandPlugin {

    public static final String OPTION_ID_PREFIX = "exiledSector_buyAnchor_";
    static final String BUY = "buy";
    static final String POPULATE_OPTIONS = "PopulateOptions";
    private final Random random;

    public ExiledSectorAnchorSaleOption() {
        this(new Random());
    }

    ExiledSectorAnchorSaleOption(Random random) {
        this.random = random;
    }

    @Override
    public boolean doesCommandAddOptions() {
        return true;
    }

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        if (dialog == null || params == null || params.size() < 2 || !SkillTreeSetting.enabled()) {
            return false;
        }
        ItemDefinition anchor = ItemDefinitions.get(params.get(0).getString(memoryMap));
        RepLevel requiredLevel = repLevel(params.get(1).getString(memoryMap));
        PersonAPI seller = dialog.getInteractionTarget() == null ? null : dialog.getInteractionTarget().getActivePerson();
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (anchor == null || anchor.type() != ItemType.WORMHOLE_ANCHOR || !FactionFleetDrops.available(anchor) || requiredLevel == null
                || seller == null || playerFleet == null) {
            return false;
        }
        Offer offer = new Offer(anchor, WormholeAnchorDefinitions.market(anchor.id()).price(), seller, requiredLevel);
        if (params.size() > 2 && BUY.equals(params.get(2).getString(memoryMap))) {
            if (offer.trusted() && playerFleet.getCargo().getCredits().get() >= offer.price()) {
                buy(dialog, playerFleet, offer);
            }
            FireAll.fire(null, dialog, memoryMap, POPULATE_OPTIONS);
            return true;
        }
        addOption(dialog.getOptionPanel(), offer, playerFleet.getCargo().getCredits().get() >= offer.price());
        return true;
    }

    record Offer(ItemDefinition anchor, int price, PersonAPI seller, RepLevel requiredLevel) {

        boolean trusted() {
            return seller.getRelToPlayer().isAtWorst(requiredLevel);
        }
    }

    static RepLevel repLevel(String levelName) {
        for (RepLevel level : RepLevel.values()) {
            if (level.name().equalsIgnoreCase(levelName)) {
                return level;
            }
        }
        return null;
    }

    private void buy(InteractionDialogAPI dialog, CampaignFleetAPI playerFleet, Offer offer) {
        ItemData bought = ItemData.rolled(offer.anchor(), random.nextLong());
        SpecialItemData special = bought.toSpecialItem();
        playerFleet.getCargo().getCredits().subtract(offer.price());
        playerFleet.getCargo().addSpecial(special, 1f);
        AddRemoveCommodity.addCreditsLossText(offer.price(), dialog.getTextPanel());
        AddRemoveCommodity.addItemGainText(special, 1, dialog.getTextPanel());
        WormholeAnchorDefinitions.recordFound(List.of(bought), Global.getSector(), "bought from a contact");
        LootTaken.report();
    }

    private static void addOption(OptionPanelAPI options, Offer offer, boolean affordable) {
        String optionId = OPTION_ID_PREFIX + offer.anchor().id();
        if (options.hasOption(optionId)) {
            return;
        }
        String name = offer.anchor().displayName();
        String credits = Misc.getDGSCredits(offer.price());
        options.addOption(I18n.forGameText(() -> Translation.msg("socketable.anchor.sale.option").arg("name", name).text()), optionId,
                tooltip(offer, credits, affordable));
        if (!offer.trusted() || !affordable) {
            options.setEnabled(optionId, false);
            return;
        }
        options.addOptionConfirmation(optionId,
                I18n.forGameText(() -> Translation.msg("socketable.anchor.sale.confirm").arg("name", name).arg("price", credits).text()),
                Translation.gameText("socketable.anchor.sale.confirmYes"), Translation.gameText("socketable.anchor.sale.confirmNo"));
    }

    static String tooltip(Offer offer, String credits, boolean affordable) {
        if (!offer.trusted()) {
            return I18n.forGameText(() -> Translation.msg("socketable.anchor.sale.untrusted").arg("price", credits)
                    .arg("person", offer.seller().getNameString()).arg("level", offer.requiredLevel().getDisplayName()).text());
        }
        return I18n.forGameText(() -> Translation.msg(affordable ? "socketable.anchor.sale.tooltip" : "socketable.anchor.sale.tooShort")
                .arg("price", credits).text());
    }
}
