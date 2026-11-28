package exiledsector.skills.skilleffect.special;

enum CyberwarfareAttack {

    MAKESHIFT_SUITE(IntrusionProfile.MAKESHIFT_CYBERWARFARE_SUITE, IntrusionHack.COOLDOWN_SECONDS, false, "exiledSector_makeshiftCyberwarfareSuite_",
            "combat.intrusion.makeshiftSuiteTitle", "combat.intrusion.", null, null),
    SHIP_INTRUSION(IntrusionProfile.CYBERWARFARE_PROTOCOLS, IntrusionHack.COOLDOWN_SECONDS, true, "exiledSector_cyberwarfare_",
            "combat.intrusion.cyberwarfareTitle", "combat.intrusion.", "sotf_cyberwarfare_shipcdvisual",
            "data.scripts.campaign.skills.SotfCyberwarfare$SotfCyberwarfareShipHackScript"),
    FIGHTER_OVERRIDE(null, 15f, true, "exiledSector_fighterOverride_", "combat.intrusion.fighterOverrideTitle", "combat.intrusion.fighter.",
            "sotf_cyberwarfare_fightercdvisual", "data.scripts.campaign.skills.SotfCyberwarfare$SotfCyberwarfareFighterHackScript");

    private final IntrusionProfile profile;
    private final float baseCooldownSeconds;
    private final boolean usesSotfCyberwarfareStats;
    private final String statusIdPrefix;
    private final String titleKey;
    private final String statusKeyPrefix;
    private final String ringVisualKey;
    private final String sotfScriptClass;

    CyberwarfareAttack(IntrusionProfile profile, float baseCooldownSeconds, boolean usesSotfCyberwarfareStats, String statusIdPrefix,
                       String titleKey, String statusKeyPrefix, String ringVisualKey, String sotfScriptClass) {
        this.profile = profile;
        this.baseCooldownSeconds = baseCooldownSeconds;
        this.usesSotfCyberwarfareStats = usesSotfCyberwarfareStats;
        this.statusIdPrefix = statusIdPrefix;
        this.titleKey = titleKey;
        this.statusKeyPrefix = statusKeyPrefix;
        this.ringVisualKey = ringVisualKey;
        this.sotfScriptClass = sotfScriptClass;
    }

    IntrusionProfile profile() {
        return profile;
    }

    boolean intrusion() {
        return profile != null;
    }

    float baseCooldownSeconds() {
        return baseCooldownSeconds;
    }

    boolean usesSotfCyberwarfareStats() {
        return usesSotfCyberwarfareStats;
    }

    String statusId(String shipId) {
        return statusIdPrefix + shipId;
    }

    String titleKey() {
        return titleKey;
    }

    String statusKey(String status) {
        return statusKeyPrefix + status;
    }

    String ringVisualKey() {
        return ringVisualKey;
    }

    String sotfScriptClass() {
        return sotfScriptClass;
    }
}
