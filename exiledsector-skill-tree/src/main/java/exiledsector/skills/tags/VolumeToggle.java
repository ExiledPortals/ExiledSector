package exiledsector.skills.tags;

import exiledsector.ModSettings;
import exiledsector.compat.IxBattlegroupCompat;
import exiledsector.compat.LostSectorCompat;
import exiledsector.compat.NightcrossCompat;
import exiledsector.compat.RandomAssortmentCompat;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.compat.TaniaCompat;

import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

public enum VolumeToggle {
    LOST_SECTOR("exiledSector_lostSectorArea", Set.of("enigma", "kesteven"), LostSectorCompat::isModEnabled, true,
            "settings.volumes.lostSector"),
    RANDOM_ASSORTMENT("exiledSector_randomAssortmentArea", Set.of("exotech", "abyss"), RandomAssortmentCompat::isModEnabled, false,
            "settings.volumes.randomAssortment"),
    NIGHTCROSS("exiledSector_nightcrossArea", Set.of("nightcross", "stargazer"), NightcrossCompat::isModEnabled, true,
            "settings.volumes.nightcross"),
    TANIA("exiledSector_taniaArea", Set.of("tania"), TaniaCompat::isModEnabled, false, "settings.volumes.tania"),
    IX_BATTLEGROUP("exiledSector_ixBattlegroupArea", Set.of("ix_battlegroup"), IxBattlegroupCompat::isModEnabled, false,
            "settings.volumes.ixBattlegroup"),
    SECRETS_OF_THE_FRONTIER("exiledSector_melodicArea", Set.of(SkillTags.MELODIC_VOLUME, SkillTags.DUSTKEEPER_VOLUME),
            () -> SecretsOfTheFrontierCompat.TARGET.isEnabled(), false, "settings.volumes.melodic");

    private final String fieldId;
    private final Set<String> volumes;
    private final BooleanSupplier modInstalled;
    private final boolean canForceOn;
    private final String settingsKey;

    VolumeToggle(String fieldId, Set<String> volumes, BooleanSupplier modInstalled, boolean canForceOn, String settingsKey) {
        this.fieldId = fieldId;
        this.volumes = volumes;
        this.modInstalled = modInstalled;
        this.canForceOn = canForceOn;
        this.settingsKey = settingsKey;
    }

    public String fieldId() {
        return fieldId;
    }

    public Set<String> volumes() {
        return volumes;
    }

    public String settingsKey() {
        return settingsKey;
    }

    public List<String> options() {
        return canForceOn ? VolumeToggles.OPTIONS : VolumeToggles.REQUIRED_MOD_OPTIONS;
    }

    public boolean modInstalled() {
        return modInstalled.getAsBoolean();
    }

    Set<String> disabledVolumes() {
        return disabledVolumes(ModSettings.stringOr(fieldId, VolumeToggles.AUTO), modInstalled());
    }

    Set<String> disabledVolumes(String setting, boolean installed) {
        return isShown(setting, installed) ? Set.of() : volumes;
    }

    private boolean isShown(String setting, boolean installed) {
        if (!canForceOn) {
            return installed && !VolumeToggles.OFF.equals(setting);
        }
        return switch (setting == null ? VolumeToggles.AUTO : setting) {
            case VolumeToggles.ON -> true;
            case VolumeToggles.OFF -> false;
            default -> installed;
        };
    }

    static VolumeToggle forVolume(String volume) {
        for (VolumeToggle toggle : values()) {
            if (toggle.volumes.contains(volume)) {
                return toggle;
            }
        }
        return null;
    }
}
