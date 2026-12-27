package exiledsector.skills.npc.build;

public record NpcBuildStep(String nodeId, String outcome) {

    public static final String ALLOCATED = "allocated";
    public static final String GOAL = "allocated: goal";
    public static final String PATH_TO_GOAL = "allocated: path to goal";
    public static final String PAYOFF = "allocated: role payoff";
    public static final String TARGETING_CORE = "allocated: targeting core";
    public static final String SHIELD_LAYER = "allocated: shield layer first";
    public static final String SAFETY_OVERRIDES = "allocated: safety overrides build";
    public static final String FLUX_RESERVATION = "allocated: flux reservation for granted auras";
    public static final String PATH_TO_FLUX_RESERVATION = "allocated: path to flux reservation";
    public static final String PATH_TO_PAYOFF = "allocated: path to role payoff";
    public static final String ROLE_CHOSEN = "role chosen: ";
    public static final String SECONDARY_ROLE_CHOSEN = "secondary role chosen: ";
    public static final String IDENTITY_CHOSEN = "identity chosen: ";
    public static final String WORMHOLE_EXIT = "allocated: wormhole exit";
    public static final String BUILDAROUND = "allocated: buildaround node";
    public static final String PATH_TO_BUILDAROUND = "allocated: path to buildaround node";
    public static final String ANCHOR_SOCKETED = "wormhole anchor socketed for the buildaround: ";
    public static final String BUILDAROUND_MISSED = "buildaround node out of reach: ";
    public static final String OPTIONAL_BUILDAROUND_MISSED = "optional buildaround node out of reach: ";
    public static final String PATH_TO_CONVERTED_HULLMOD = "allocated: path to converted hullmod ";
    public static final String CONVERTED_HULLMOD = "allocated: converts hullmod ";
    public static final String FREED_OP_SUFFIX = " (OP freed by stripped hullmods)";
    public static final String HULLMOD_KEPT = "hullmod kept, equivalent node out of reach: ";
    public static final String HULLMOD_REMOVED = "hullmod removed, never taken on this ship: ";
    public static final String INVALID_ROOT = "invalid root: ";
    public static final String GRANTED = "granted by the fleet, free";
    public static final String GRANT_SKIPPED = "fleet grant skipped, not allowed on this ship";
}
