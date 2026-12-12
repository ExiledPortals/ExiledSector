package exiledsector.ui.market;

import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.CoreUIAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.submarkets.BaseSubmarketPlugin;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.ui.VanillaText;

public class CraftingBenchSubmarket extends BaseSubmarketPlugin {

    private static final float TOOLTIP_PAD = 10f;

    @Override
    public String getName() {
        return Translation.gameText("ui.marketBench.name");
    }

    @Override
    public void updateCargoPrePlayerInteraction() {
    }

    @Override
    public void advance(float amount) {
    }

    @Override
    public float getTariff() {
        return 0f;
    }

    @Override
    public boolean isEnabled(CoreUIAPI ui) {
        return true;
    }

    @Override
    public boolean isFreeTransfer() {
        return true;
    }

    @Override
    public boolean isParticipatesInEconomy() {
        return false;
    }

    @Override
    public boolean showInFleetScreen() {
        return false;
    }

    @Override
    public PlayerEconomyImpactMode getPlayerEconomyImpactMode() {
        return PlayerEconomyImpactMode.NONE;
    }

    @Override
    public boolean isIllegalOnSubmarket(String commodityId, TransferAction action) {
        return true;
    }

    @Override
    public boolean isIllegalOnSubmarket(CargoStackAPI stack, TransferAction action) {
        return true;
    }

    @Override
    public boolean isIllegalOnSubmarket(FleetMemberAPI member, TransferAction action) {
        return true;
    }

    @Override
    public String getIllegalTransferText(CargoStackAPI stack, TransferAction action) {
        return Translation.gameText("ui.marketBench.noTransfer");
    }

    @Override
    public String getIllegalTransferText(FleetMemberAPI member, TransferAction action) {
        return Translation.gameText("ui.marketBench.noTransfer");
    }

    @Override
    public boolean hasCustomTooltip() {
        return true;
    }

    @Override
    public boolean isTooltipExpandable() {
        return false;
    }

    @Override
    public void createTooltip(CoreUIAPI ui, TooltipMakerAPI tooltip, boolean expanded) {
        I18n.forGameText(() -> {
            VanillaText.plainPara(tooltip, Translation.text("ui.craftingBench.title"), 0f, Misc.getBasePlayerColor());
            VanillaText.plainPara(tooltip, Translation.text("ui.marketBench.tooltip"), TOOLTIP_PAD, Misc.getTextColor());
        });
    }
}
