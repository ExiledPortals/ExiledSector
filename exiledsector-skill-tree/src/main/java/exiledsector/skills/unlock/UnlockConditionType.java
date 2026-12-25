package exiledsector.skills.unlock;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.compat.AbyssSingularity;
import exiledsector.compat.LostSectorCompat;
import exiledsector.compat.LostSectorUnlocks;
import exiledsector.compat.NightcrossCompat;
import exiledsector.compat.NightcrossUnlocks;
import exiledsector.compat.RandomAssortmentCompat;
import exiledsector.compat.TaniaCompat;
import exiledsector.compat.TaniaUnlocks;
import exiledsector.items.anchor.AnchorJanusGate;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.tags.VolumeToggles;

import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

public enum UnlockConditionType {
    BLUEPRINT(UnlockConditionOverrides.DISABLE_BLUEPRINT_FIELD_ID, (condition, shipData) -> PlayerUnlockChecks.isBlueprintKnown(condition)),
    CHARACTER_STAT(UnlockConditionOverrides.DISABLE_CHARACTER_STAT_FIELD_ID, (condition, shipData) -> PlayerUnlockChecks.hasCharacterStat(condition)),
    MIN_SHIP_LEVEL(UnlockConditionOverrides.DISABLE_MIN_SHIP_LEVEL_FIELD_ID, PlayerUnlockChecks::hasMinShipLevel),
    MEMORY_FLAG(UnlockConditionOverrides.DISABLE_MEMORY_FLAG_FIELD_ID, (condition, shipData) -> PlayerUnlockChecks.hasMemoryFlag(condition)),
    RAT_PLAYER_EXOSHIP(ModGate.of(RandomAssortmentCompat::isModEnabled, sector -> RandomAssortmentCompat.exoshipConfirmedRecovered())),
    RAT_SINGULARITY_DEFEATED(ModGate.of(RandomAssortmentCompat::isModEnabled, AbyssSingularity::isGateOpen)),
    ANCHOR_FOUND(new ModGate(VolumeToggles::modInstalledFor, AnchorFinds::isFound), true),
    NIGHTCROSS_EXISTENTIAL_THREAT_DEFEATED(ModGate.of(NightcrossCompat::isModEnabled, NightcrossUnlocks::isExistentialThreatDefeated)),
    NIGHTCROSS_ANCIENT_PROTOTYPE_FOUND(ModGate.of(NightcrossCompat::isModEnabled, NightcrossUnlocks::isAncientPrototypeFound)),
    LOST_SECTOR_FROZEN_HEART_VISITED(ModGate.of(LostSectorCompat::isModEnabled, LostSectorUnlocks::isFrozenHeartSystemVisited)),
    TANIA_BLOOD_TRAIL_DEFEATED(ModGate.of(TaniaCompat::isModEnabled, TaniaUnlocks::isBloodTrailDefeated)),
    TANIA_FROST_FIRE_DEFEATED(ModGate.of(TaniaCompat::isModEnabled, TaniaUnlocks::isFrostFireDefeated)),
    TANIA_LAST_STRIVE_COMPLETED(ModGate.of(TaniaCompat::isModEnabled, TaniaUnlocks::isLastStriveCompleted)),
    THREAT_FOUGHT(ModGate.of(() -> true, sector -> FactionEncounterGate.THREAT.isMet(sector))),
    REMNANT_FOUGHT(ModGate.of(() -> true, sector -> FactionEncounterGate.REMNANT.isMet(sector))),
    DWELLER_FOUGHT(ModGate.of(() -> true, sector -> FactionEncounterGate.DWELLER.isMet(sector))),
    OMEGA_FOUND(ModGate.of(() -> true, sector -> FactionEncounterGate.OMEGA.isMet(sector))),
    MOTHERSHIP_DEFEATED(ModGate.of(() -> true, sector -> DefeatedHullGate.MOTHERSHIP.isMet(sector))),
    STABLE_LOCATIONS_REVEALED(ModGate.of(() -> true, AnchorJanusGate::revealsStableLocations));

    interface Check {

        boolean isSatisfied(UnlockCondition condition, ShipSkillData shipData);
    }

    record ModGate(Predicate<String> modEnabled, BiPredicate<SectorAPI, String> passed) {

        static ModGate of(BooleanSupplier modEnabled, Predicate<SectorAPI> passed) {
            return new ModGate(volume -> modEnabled.getAsBoolean(), (sector, volume) -> passed.test(sector));
        }

        boolean isOpen(SectorAPI sector, String volume, boolean relocked) {
            return !modEnabled.test(volume) || !relocked && passed.test(sector, volume);
        }
    }

    private final String overrideFieldId;
    private final ModGate modGate;
    private final boolean takesVolume;
    private final Check check;

    UnlockConditionType(ModGate modGate) {
        this(modGate, false);
    }

    UnlockConditionType(ModGate modGate, boolean takesVolume) {
        this.overrideFieldId = UnlockConditionOverrides.DISABLE_MEMORY_FLAG_FIELD_ID;
        this.modGate = modGate;
        this.takesVolume = takesVolume;
        this.check = (condition, shipData) -> isModGateOpen(condition);
    }

    UnlockConditionType(String overrideFieldId, Check playerCheck) {
        this.overrideFieldId = overrideFieldId;
        this.modGate = null;
        this.takesVolume = false;
        this.check = playerCheck;
    }

    public String overrideFieldId() {
        return overrideFieldId;
    }

    public boolean isModGate() {
        return modGate != null;
    }

    public boolean takesVolume() {
        return takesVolume;
    }

    public boolean metWithModInstalled(SectorAPI sector, String volume) {
        return modGate != null && modGate.modEnabled().test(volume) && modGate.passed().test(sector, volume);
    }

    public boolean failsOpen() {
        return isModGate();
    }

    boolean isSatisfied(UnlockCondition condition, ShipSkillData shipData) {
        return check.isSatisfied(condition, shipData);
    }

    private boolean isModGateOpen(UnlockCondition condition) {
        SectorAPI sector = Global.getSector();
        return modGate.isOpen(sector, condition.getKey(), RelockedGates.isRelocked(sector, this));
    }

    ModGate modGate() {
        return modGate;
    }
}
