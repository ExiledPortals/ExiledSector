package exiledsector.ui.socket;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.i18n.Message;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.custody.HeldItem;
import exiledsector.items.custody.HeldItemTransfer;
import exiledsector.items.custody.ShipPlace;
import exiledsector.skills.ShipHullSizes;

import java.util.Locale;

public final class HeldItemText {

    private HeldItemText() {
    }

    public static String whereabouts(HeldItem heldItem) {
        FleetMemberAPI member = heldItem.member();
        String key = switch (heldItem.reach()) {
            case IN_FLEET -> "ui.socketStorage.cell.installed";
            case STORED -> "ui.socketStorage.held.stored";
            case OTHER_FLEET -> "ui.socketStorage.held.otherFleet";
            case INDUSTRIAL_EVOLUTION -> "ui.socketStorage.held.industrialEvolution";
            case DOCKED -> "ui.socketStorage.held.docked";
            case LOST -> "ui.socketStorage.held.lost";
        };
        Message message = Translation.msg(key);
        if (member != null) {
            message.arg("ship", member.getShipName()).arg("hull", hullName(member)).arg("size", sizeName(member));
        }
        if (heldItem.place() != null && heldItem.place().kind() == ShipPlace.Kind.STORAGE) {
            message.arg("submarket", heldItem.place().submarketName()).arg("market", heldItem.place().marketName());
        }
        return message.text();
    }

    public static String dockFirst(HeldItem heldItem) {
        String marketName = heldItem.place() == null ? null : heldItem.place().marketName();
        return Translation.msg("ui.socketStorage.held.dockFirst").arg("market", marketName == null ? "" : marketName).text();
    }

    private static String unreachable(HeldItem heldItem) {
        if (heldItem == null) {
            return null;
        }
        return heldItem.reach() == HeldItem.Reach.STORED ? dockFirst(heldItem) : whereabouts(heldItem);
    }

    public static String outcome(HeldItemTransfer.Outcome outcome, Item item, HeldItem heldItem) {
        String shipName = heldItem == null || heldItem.member() == null ? "" : heldItem.member().getShipName();
        String occupantName = outcome.occupant() == null ? "" : outcome.occupant().name();
        return switch (outcome.result()) {
            case MOVED -> null;
            case SWAPPED -> Translation.msg("ui.socketStorage.transfer.swapped").arg("occupant", occupantName).arg("ship", shipName).text();
            case OCCUPANT_STORED -> Translation.msg("ui.socketStorage.transfer.occupantStored").arg("occupant", occupantName).text();
            case UNREACHABLE -> unreachable(heldItem);
            case TARGET_REFUSED -> outcome.refusal();
            case SLOT_FULL -> Translation.msg("ui.socketStorage.transfer.slotFull").arg("occupant", occupantName).arg("ship", shipName).text();
            case FAILED -> Translation.msg("ui.socketStorage.transfer.failed").arg("name", item.name()).text();
        };
    }

    private static String hullName(FleetMemberAPI member) {
        return member.getHullSpec() == null ? "" : member.getHullSpec().getHullName();
    }

    private static String sizeName(FleetMemberAPI member) {
        HullSize hullSize = ShipHullSizes.of(member);
        return ShipHullSizes.isShipSize(hullSize) ? ShipHullSizes.displayName(hullSize).toLowerCase(Locale.ROOT) : "";
    }
}
