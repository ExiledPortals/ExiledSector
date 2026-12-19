package exiledsector.items.schematic;

import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.i18n.Translation;

import java.util.List;

public class MasterSchematicItemPlugin extends SchematicItemPlugin {

    @Override
    protected ShipSchematic schematic() {
        return MasterSchematic.INSTANCE;
    }

    @Override
    protected String iconPath() {
        return MasterSchematic.ICON_PATH;
    }

    @Override
    protected void writeTooltip(TooltipMakerAPI tooltip) {
        MasterSchematicTooltip.write(tooltip, () -> List.of(Translation.styled("masterSchematic.tooltip.storage")));
    }
}
