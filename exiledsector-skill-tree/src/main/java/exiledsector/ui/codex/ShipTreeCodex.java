package exiledsector.ui.codex;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.SharedUnlockData;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.codex.CodexDataV2;
import com.fs.starfarer.api.impl.codex.CodexEntryPlugin;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.ui.inspect.ShipTreeLookup;

import java.util.ArrayList;
import java.util.List;

public final class ShipTreeCodex {

    private ShipTreeCodex() {
    }

    public static void openTree(FleetMemberAPI member) {
        if (member == null || Global.getSettings().isShowingCodex()) {
            return;
        }
        ShipTreeLookup.ShipTree shipTree = SkillTreeSetting.enabled() ? SkillTreeCodexListener.treeOf(member) : null;
        if (shipTree == null) {
            Global.getSettings().showCodex(member);
            return;
        }
        if (member.getHullSpec().hasTag(Tags.CODEX_UNLOCKABLE)) {
            SharedUnlockData.get().reportPlayerAwareOfShip(CodexDataV2.getFleetMemberBaseHullId(member), true);
        }
        ItemCodex.refreshUnlocks(Global.getSector());
        List<CodexEntryPlugin> memberEntries = CodexDataV2.createTempFleetMemberEntry(member);
        if (memberEntries.isEmpty()) {
            return;
        }
        List<CodexEntryPlugin> entries = new ArrayList<>();
        entries.add(SkillTreeCodexListener.linkedTreeEntry(memberEntries.get(0), member, shipTree));
        entries.addAll(memberEntries);
        Global.getSettings().showCodex(entries);
    }
}
