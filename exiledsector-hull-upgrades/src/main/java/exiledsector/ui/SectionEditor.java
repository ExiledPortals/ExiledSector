package exiledsector.ui;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.FluxReservationPreview;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.items.hull.HullUpgradePoints;
import exiledsector.items.hull.HullItem;
import exiledsector.items.hull.HullUpgradeRules;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.items.pattern.HullPattern;
import exiledsector.items.pattern.HullPatternActivity;
import exiledsector.items.pattern.HullPatterns;
import exiledsector.items.pattern.HullTypes;
import exiledsector.items.schematic.RefitSchematic;
import exiledsector.items.schematic.RefitSchematicTooltip;
import exiledsector.items.hull.ShipSection;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSections;
import exiledsector.skills.ShipSkillData;
import exiledsector.ui.refit.ShipEditSession;
import lunalib.lunaRefit.BaseRefitButton;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

final class SectionEditor {

    private final ShipEditSession shipEdit;
    private final BaseRefitButton refitButton;
    private int seenDataRevision;
    private int seenEditRevision;
    private String lastRefusal;

    SectionEditor(FleetMemberAPI member, ShipVariantAPI variant, BaseRefitButton refitButton) {
        this.shipEdit = new ShipEditSession(member, variant);
        this.refitButton = refitButton;
        rememberSeenRevisions();
    }

    /*
     * @sps section-editor.revision
     * @what Read the ship edit session's revision for change detection.
     * @params none
     * @sideEffects none
     * @returns The current edit revision, independent of the last revision seen by the editor.
     */
    int revision() {
        return shipEdit.revision();
    }

    void syncOutsideChanges() {
        if (data().revision() != seenDataRevision && shipEdit.revision() == seenEditRevision) {
            apply(true, false);
        }
        rememberSeenRevisions();
    }

    private void rememberSeenRevisions() {
        seenDataRevision = data().revision();
        seenEditRevision = shipEdit.revision();
    }

    List<ShipSections.UnlockedSection> sections() {
        return ShipSections.forVariant(data(), shipEdit.variant());
    }

    int hullUpgradePoints() {
        return HullUpgradePoints.of(data());
    }

    int unspentHullUpgradePoints() {
        return HullUpgradePoints.unspent(data());
    }

    HullUpgradeRules.UpgradeBlock schematicBlock(RefitSchematic schematic, int schematicsInStorage) {
        return HullUpgradeRules.upgradeBlock(data(), schematic, schematicsInStorage);
    }

    HullUpgradeRules.MasterSchematicBlock masterSchematicBlock(int schematicsInStorage) {
        return HullUpgradeRules.masterSchematicBlock(data(), schematicsInStorage);
    }

    boolean applyMasterSchematic() {
        return apply(HullUpgradeRules.applyMasterSchematic(data(), ItemStore.get()), true);
    }

    boolean isSectionUnlocked(ShipSection section) {
        return section != null && data().isSectionUnlocked(section.id());
    }

    Map<SkillEffect, Float> affinityTotals() {
        return SkillTreeHullMod.affinityTotals(data(), shipEdit.member(), shipEdit.variant());
    }

    HullSize hullSize() {
        return shipEdit.hullSize();
    }

    String unmetRequirement(ShipSection section) {
        return ShipSections.unmetRequirement(section, shipEdit.currentFit());
    }

    Predicate<Item> fitsShip() {
        return HullItem.suitedTo(shipEdit.currentFit());
    }

    boolean applySchematic(RefitSchematic schematic) {
        return apply(HullUpgradeRules.applySchematic(data(), schematic, ItemStore.get()), true);
    }

    boolean unlockSection(ShipSection section) {
        return apply(HullUpgradeRules.unlock(data(), section, shipEdit.currentFit()), true);
    }

    boolean lockSection(ShipSection section) {

        return apply(HullUpgradeRules.lock(data(), section), false);
    }

    boolean installInSection(ShipSection section, Item item) {
        if (HullUpgradeRules.canSocket(data(), section, item, shipEdit.currentFit(), ShipSkillDataManager.all())
                && overReserves(FluxReservationPreview.Action.SOCKET_ITEM, copy -> copy.installInSection(section.id(), item.id()))) {
            return false;
        }
        return apply(HullUpgradeRules.socket(data(), section, item, shipEdit.currentFit(), ShipSkillDataManager.all()), true);
    }

    boolean removeFromSection(ShipSection section) {
        return apply(data().removeFromSection(section.id()) != null, false);
    }

    boolean restoreInSection(ShipSection section, Item item) {
        return apply(HullUpgradeRules.socket(data(), section, item, shipEdit.currentFit(), ShipSkillDataManager.all()), false);
    }

    String installReservationRefusal(ShipSection section, Item item) {
        overReserves(FluxReservationPreview.Action.SOCKET_ITEM, copy -> copy.installInSection(section.id(), item.id()));
        return lastRefusal;
    }

    String swapOutReservationRefusal(ShipSection section, Item replacement) {
        if (replacement == null || !accepts(section, replacement)) {
            return null;
        }
        overReserves(FluxReservationPreview.Action.SWAP_ITEMS, copy -> {
            copy.removeFromSection(section.id());
            copy.installInSection(section.id(), replacement.id());
        });
        return lastRefusal;
    }

    void rememberRefusal(String refusal) {
        if (refusal != null) {
            lastRefusal = refusal;
        }
    }

    String takeRefusal() {
        String refusal = lastRefusal;
        lastRefusal = null;
        return refusal;
    }

    private boolean overReserves(FluxReservationPreview.Action action, Consumer<ShipSkillData> change) {
        lastRefusal = FluxReservationPreview.of(shipEdit.member(), shipEdit.variant(), data(), change).refusal(action);
        return lastRefusal != null;
    }

    String shipId() {
        return shipEdit.member().getId();
    }

    Item occupant(ShipSection section) {
        return section == null ? null : ItemStore.lookup(data().getSectionItem(section.id()));
    }

    boolean accepts(ShipSection section, Item item) {
        return socketBlock(section, item) == null;
    }

    String transferRefusal(ShipSection section, Item item) {
        HullUpgradeRules.SocketBlock block = socketBlock(section, item);
        if (block == null) {
            return null;
        }
        return switch (block) {
            case WRONG_SECTION -> Translation.msg("ui.socketStorage.transfer.noFit").arg("name", item.name()).text();
            case SECTION_LOCKED -> Translation.msg("framework.transfer.locked").arg("name", item.name()).arg("type", section.displayName()).text();
            case UNMET_REQUIREMENT -> Translation.msg("framework.transfer.needs").arg("name", item.name())
                    .arg("requirement", RefitSchematicTooltip.requirementText(((HullItem) item).unmetRequirement(shipEdit.currentFit()))).text();
        };
    }

    private HullUpgradeRules.SocketBlock socketBlock(ShipSection section, Item item) {
        return HullUpgradeRules.socketBlock(data(), section, item, shipEdit.currentFit());
    }

    String patternShipName() {
        HullPattern pattern = HullPatterns.get().ofFollower(shipEdit.member().getId());
        FleetMemberAPI patternMember = HullPatternActivity.activePatternMember(pattern);
        return patternMember != null ? patternMember.getShipName() : HullTypes.displayName(pattern == null ? null : pattern.hullType());
    }

    void patternChanged(boolean paidSound) {
        apply(true, paidSound);
    }

    private ShipSkillData data() {
        return shipEdit.data();
    }

    private boolean apply(boolean applied, boolean socketedSound) {
        if (!shipEdit.changed(applied)) {
            return false;
        }
        if (refitButton != null) {
            refitButton.refreshVariant();
        }
        if (socketedSound) {
            SkillTreeSounds.socketed();
        }
        return true;
    }
}
