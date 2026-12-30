package exiledsector.charts.wormhole;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.abilities.BaseAbilityPlugin;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.ui.CampaignMessages;
import exiledsector.ui.VanillaText;

public class MobileGatewayAbility extends BaseAbilityPlugin {

    private static final float TOOLTIP_PAD = 10f;

    /*
     * @sps mobile-gateway-ability.is-usable
     * @what Tell whether the player can place the gateway right now.
     * @params none
     * @sideEffects none
     * @returns True when the player fleet can place and pay for the gateway and no dialog is open.
     */
    @Override
    public boolean isUsable() {
        CampaignFleetAPI fleet = getFleet();
        CampaignUIAPI campaignUI = Global.getSector().getCampaignUI();
        return super.isUsable() && fleet != null && fleet.isPlayerFleet() && campaignUI != null && !campaignUI.isShowingDialog()
                && MobileGateway.blockerFor(fleet, MobileGateway.cost()).allowsPlacing();
    }

    /*
     * @sps mobile-gateway-ability.press-button
     * @what Ask the player to confirm the price before placing the gateway.
     * @params none
     * @sideEffects Opens a confirmation dialog when usable. Confirming places the gateway at the price shown.
     */
    @Override
    public void pressButton() {
        if (!isUsable()) {
            return;
        }
        MobileGateway.Cost cost = MobileGateway.cost();
        StarSystemAPI current = MobileGateway.system(Global.getSector());
        String question = I18n.forGameText(() -> current == null
                ? Translation.msg("chart.mobileGateway.confirm.place").arg("credits", Misc.getDGSCredits(cost.credits()))
                        .arg("fuel", Misc.getWithDGS(cost.fuel())).arg("supplies", Misc.getWithDGS(cost.supplies())).text()
                : Translation.msg("chart.mobileGateway.confirm.move").arg("system", current.getName()).arg("credits", Misc.getDGSCredits(cost.credits()))
                        .arg("fuel", Misc.getWithDGS(cost.fuel())).arg("supplies", Misc.getWithDGS(cost.supplies())).text());
        Global.getSector().getCampaignUI().showConfirmDialog(question, Translation.gameText("chart.mobileGateway.confirm.yes"),
                Translation.gameText("chart.mobileGateway.confirm.no"), () -> place(cost), null);
    }

    /*
     * @sps mobile-gateway-ability.place
     * @what Place the gateway and report the result.
     * @params cost - Price the player confirmed.
     * @sideEffects Places the gateway and charges the fleet when allowed. Shows a campaign message either way.
     */
    private static void place(MobileGateway.Cost cost) {
        SectorAPI sector = Global.getSector();
        MobileGateway.Blocker blocker = MobileGateway.place(sector, cost);
        if (blocker.allowsPlacing()) {
            CampaignMessages.plain(Translation.gameText("chart.mobileGateway.placed"), Misc.getPositiveHighlightColor());
        } else {
            CampaignMessages.plain(Translation.gameText(blocker.reasonKey()), Misc.getNegativeHighlightColor());
        }
    }

    /*
     * @sps mobile-gateway-ability.create-tooltip
     * @what Describe the ability, its price, the gateway's current system and anything that blocks it.
     * @params tooltip - Tooltip to fill.
     * @params expanded - Unused. The tooltip has no expanded form.
     * @sideEffects Adds text to the tooltip.
     */
    @Override
    public void createTooltip(TooltipMakerAPI tooltip, boolean expanded) {
        CampaignFleetAPI fleet = getFleet();
        CargoAPI cargo = fleet == null ? null : fleet.getCargo();
        MobileGateway.Cost cost = MobileGateway.cost();
        StarSystemAPI current = MobileGateway.system(Global.getSector());
        tooltip.addTitle(Translation.gameText("chart.mobileGateway.name"));
        VanillaText.plainPara(tooltip, I18n.forGameText(() -> Translation.msg("chart.mobileGateway.tooltip.effect")
                .arg("tier", MobileGateway.MAX_TIER).text()), TOOLTIP_PAD, Misc.getTextColor());
        VanillaText.addPara(tooltip, I18n.forGameText(() -> Translation.msg("chart.mobileGateway.tooltip.cost")
                .arg("credits", amount(Misc.getDGSCredits(cost.credits()), cargo != null && cargo.getCredits().get() >= cost.credits()))
                .arg("fuel", amount(Misc.getWithDGS(cost.fuel()), cargo != null && cargo.getFuel() >= cost.fuel()))
                .arg("supplies", amount(Misc.getWithDGS(cost.supplies()), cargo != null && cargo.getSupplies() >= cost.supplies()))
                .styled()), TOOLTIP_PAD, Misc.getTextColor());
        if (current != null) {
            VanillaText.plainPara(tooltip, I18n.forGameText(() -> Translation.msg("chart.mobileGateway.tooltip.location")
                    .arg("system", current.getName()).text()), TOOLTIP_PAD, Misc.getTextColor());
        }
        MobileGateway.Blocker blocker = MobileGateway.blockerFor(fleet, cost);
        if (!blocker.allowsPlacing()) {
            VanillaText.plainPara(tooltip, Translation.gameText(blocker.reasonKey()), TOOLTIP_PAD, Misc.getNegativeHighlightColor());
        }
    }

    /*
     * @sps mobile-gateway-ability.amount
     * @what Colour one part of the price by whether the fleet can pay it.
     * @params text - Formatted amount.
     * @params enough - Whether the fleet carries that much.
     * @sideEffects none
     * @returns Highlighted text, or bad-coloured text when the fleet is short.
     */
    private static StyledText amount(String text, boolean enough) {
        return StyledText.styled(text, enough ? Style.HIGHLIGHT : Style.BAD);
    }

    /*
     * @sps mobile-gateway-ability.tooltip-expandable
     * @what Report that the tooltip has a single form.
     * @params none
     * @sideEffects none
     * @returns False.
     */
    @Override
    public boolean isTooltipExpandable() {
        return false;
    }

    /*
     * @sps mobile-gateway-ability.set-cooldown
     * @what Ignore cooldowns, since the ability has none.
     * @params days - Unused cooldown length.
     * @sideEffects none
     */
    @Override
    public void setCooldownLeft(float days) {
    }

    /*
     * @sps mobile-gateway-ability.cooldown
     * @what Report that the ability is never on cooldown.
     * @params none
     * @sideEffects none
     * @returns Zero.
     */
    @Override
    public float getCooldownLeft() {
        return 0f;
    }
}
