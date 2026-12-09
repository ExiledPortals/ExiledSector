package exiledsector.ui.socket;

import com.fs.starfarer.api.campaign.FactionAPI;

import java.awt.Color;

public record VanillaLook(Color base, Color dark, Color grid) {

    public static VanillaLook of(FactionAPI faction) {
        return new VanillaLook(faction.getBaseUIColor(), faction.getDarkUIColor(), faction.getGridUIColor());
    }
}
