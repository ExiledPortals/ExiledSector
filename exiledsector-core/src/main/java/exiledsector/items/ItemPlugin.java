package exiledsector.items;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.CargoTransferHandlerAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.ui.VanillaText;
import exiledsector.ui.cargo.CargoIconLook;
import exiledsector.ui.cargo.CargoIconLooks;
import exiledsector.ui.socket.ItemCodexLink;

import java.util.List;

public class ItemPlugin extends AnimatedCargoItemPlugin {

    private Item previewItem;
    private boolean previewDecoded;

    @Override
    public void init(CargoStackAPI stack) {
        super.init(stack);
        previewItem = null;
        previewDecoded = false;
    }

    private Item previewItem() {
        if (!previewDecoded) {
            previewDecoded = true;
            ItemData itemData = stack == null ? null : decode(stack.getSpecialDataIfSpecial());
            previewItem = itemData == null ? null : itemData.preview();
        }
        return previewItem;
    }

    protected ItemData decode(SpecialItemData special) {
        return ItemData.of(special);
    }

    protected String unknownNameKey() {
        return "socketable.unknown";
    }

    protected List<StyledText> footer(boolean showCodexHint) {
        return showCodexHint ? List.of(Translation.styled("socketable.tooltip.codexHint")) : List.of();
    }

    @Override
    public String getName() {
        Item preview = previewItem();
        return I18n.forGameText(() -> preview == null ? Translation.text(unknownNameKey()) : preview.name());
    }

    @Override
    public int getPrice(MarketAPI market, SubmarketAPI submarket) {
        boolean forSale = stack != null && ItemData.isMarketListing(stack.getSpecialDataIfSpecial());
        Item preview = previewItem();
        Integer price = preview == null ? null : ItemTypes.supportOf(preview).cargoPrice(preview, forSale);
        return price == null ? super.getPrice(market, submarket) : price;
    }

    @Override
    public float getTooltipWidth() {
        return ItemTooltip.width();
    }

    @Override
    public boolean isTooltipExpandable() {
        return true;
    }

    @Override
    public void createTooltip(TooltipMakerAPI tooltip, boolean expanded, CargoTransferHandlerAPI transferHandler, Object stackSource) {
        Item preview = previewItem();
        if (preview == null && Global.CODEX_TOOLTIP_MODE) {
            writeCodexTooltip(tooltip);
            addCostLabel(tooltip, ItemTooltip.PAD, transferHandler, stackSource);
            return;
        }
        String codexEntryId = preview == null ? null : ItemCodexLink.existingEntryId(preview.definitionId());
        if (codexEntryId != null) {
            tooltip.setCodexEntryId(codexEntryId);
        }
        boolean showCodexHint = codexEntryId != null && expanded;
        ItemTooltip.write(tooltip, preview, () -> footer(showCodexHint), expanded);
        addCostLabel(tooltip, ItemTooltip.PAD, transferHandler, stackSource);
    }

    private void writeCodexTooltip(TooltipMakerAPI tooltip) {
        String description = spec == null ? null : spec.getDesc();
        ItemTooltip.writeFrame(tooltip, () -> {
            if (description != null && !description.isEmpty()) {
                VanillaText.plainPara(tooltip, description, ItemTooltip.PAD, Misc.getTextColor());
            }
        }, () -> footer(false));
    }

    @Override
    protected CargoIconLook cargoLook() {
        return CargoIconLooks.forItem(previewItem());
    }

    @Override
    protected String cargoIconPath() {
        Item preview = previewItem();
        return preview == null ? ItemDefinition.FALLBACK_ICON : preview.iconPath();
    }
}
