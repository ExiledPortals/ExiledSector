package exiledsector.skills.npc.audit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

record NpcAuditProgress(int attempts, int kept, List<String> triedMemberIds, List<String> repairedCheckIds, Trial trial) {

    static final NpcAuditProgress START = new NpcAuditProgress(0, 0, List.of(), List.of(), null);
    static final String LIST_SEPARATOR = ",";
    static final String ATTEMPTS = "attempts";
    static final String KEPT = "kept";
    static final String TRIED = "tried";
    static final String CHECKS = "checks";
    static final String TRIAL_MEMBER = "trialMember";
    static final String TRIAL_CHECK = "trialCheck";
    static final String TRIAL_SHORTFALL = "trialShortfall";
    static final String TRIAL_PASSING = "trialPassing";
    static final String TRIAL_JOB = "trialJob";
    static final String TRIAL_ROLE = "trialRole";
    static final String TRIAL_SWAPPED_SLOTS = "trialSwappedSlots";
    static final String TRIAL_OTHER_MOUNTS = "trialOtherMounts";
    static final String TRIAL_OTHER_SLOTS = "trialOtherSlots";
    static final int UNCOUNTED_MOUNTS = -1;

    record Trial(String memberId, String checkId, float shortfallBefore, List<String> passingCheckIds, String previousJobId, String previousRoleId,
                 List<String> swappedSlotIds, int otherFilledMounts, List<String> otherFilledSlotIds) {

        Trial {
            passingCheckIds = List.copyOf(passingCheckIds);
            swappedSlotIds = List.copyOf(swappedSlotIds);
            otherFilledSlotIds = List.copyOf(otherFilledSlotIds);
        }

        Trial(String memberId, String checkId, float shortfallBefore, List<String> passingCheckIds, String previousJobId, String previousRoleId,
              List<String> swappedSlotIds, int otherFilledMounts) {
            this(memberId, checkId, shortfallBefore, passingCheckIds, previousJobId, previousRoleId, swappedSlotIds, otherFilledMounts, List.of());
        }

        Trial(String memberId, String checkId, float shortfallBefore, List<String> passingCheckIds, String previousJobId, String previousRoleId) {
            this(memberId, checkId, shortfallBefore, passingCheckIds, previousJobId, previousRoleId, List.of(), UNCOUNTED_MOUNTS);
        }
    }

    NpcAuditProgress {
        triedMemberIds = List.copyOf(triedMemberIds);
        repairedCheckIds = List.copyOf(repairedCheckIds);
    }

    NpcAuditProgress started(Trial started) {
        List<String> tried = new ArrayList<>(triedMemberIds);
        tried.add(started.memberId());
        List<String> checks = new ArrayList<>(repairedCheckIds);
        if (!checks.contains(started.checkId())) {
            checks.add(started.checkId());
        }
        return new NpcAuditProgress(attempts + 1, kept, tried, checks, started);
    }

    NpcAuditProgress settled(boolean trialKept) {
        return new NpcAuditProgress(attempts, trialKept ? kept + 1 : kept, triedMemberIds, repairedCheckIds, null);
    }

    Map<String, String> encode() {
        Map<String, String> encoded = new HashMap<>();
        encoded.put(ATTEMPTS, Integer.toString(attempts));
        encoded.put(KEPT, Integer.toString(kept));
        encoded.put(TRIED, String.join(LIST_SEPARATOR, triedMemberIds));
        encoded.put(CHECKS, String.join(LIST_SEPARATOR, repairedCheckIds));
        if (trial != null) {
            encoded.put(TRIAL_MEMBER, trial.memberId());
            encoded.put(TRIAL_CHECK, trial.checkId());
            encoded.put(TRIAL_SHORTFALL, Float.toString(trial.shortfallBefore()));
            encoded.put(TRIAL_PASSING, String.join(LIST_SEPARATOR, trial.passingCheckIds()));
            if (trial.previousJobId() != null) {
                encoded.put(TRIAL_JOB, trial.previousJobId());
            }
            if (trial.previousRoleId() != null) {
                encoded.put(TRIAL_ROLE, trial.previousRoleId());
            }
            if (!trial.swappedSlotIds().isEmpty()) {
                encoded.put(TRIAL_SWAPPED_SLOTS, String.join(LIST_SEPARATOR, trial.swappedSlotIds()));
            }
            encoded.put(TRIAL_OTHER_MOUNTS, Integer.toString(trial.otherFilledMounts()));
            if (!trial.otherFilledSlotIds().isEmpty()) {
                encoded.put(TRIAL_OTHER_SLOTS, String.join(LIST_SEPARATOR, trial.otherFilledSlotIds()));
            }
        }
        return encoded;
    }

    static NpcAuditProgress decode(Map<?, ?> encoded) {
        Trial trial = null;
        if (encoded.get(TRIAL_MEMBER) instanceof String memberId && encoded.get(TRIAL_CHECK) instanceof String checkId) {
            trial = new Trial(memberId, checkId, parseFloat(encoded.get(TRIAL_SHORTFALL)), list(encoded.get(TRIAL_PASSING)),
                    encoded.get(TRIAL_JOB) instanceof String jobId ? jobId : null, encoded.get(TRIAL_ROLE) instanceof String roleId ? roleId : null,
                    list(encoded.get(TRIAL_SWAPPED_SLOTS)), mountCount(encoded.get(TRIAL_OTHER_MOUNTS)), list(encoded.get(TRIAL_OTHER_SLOTS)));
        }
        return new NpcAuditProgress(parseInt(encoded.get(ATTEMPTS)), parseInt(encoded.get(KEPT)), list(encoded.get(TRIED)), list(encoded.get(CHECKS)),
                trial);
    }

    private static List<String> list(Object encoded) {
        return encoded instanceof String text && !text.isEmpty() ? Arrays.asList(text.split(LIST_SEPARATOR)) : List.of();
    }

    private static int mountCount(Object encoded) {
        return encoded instanceof String ? parseInt(encoded) : UNCOUNTED_MOUNTS;
    }

    private static int parseInt(Object encoded) {
        try {
            return encoded instanceof String text ? Integer.parseInt(text) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static float parseFloat(Object encoded) {
        try {
            return encoded instanceof String text ? Float.parseFloat(text) : 0f;
        } catch (NumberFormatException e) {
            return 0f;
        }
    }
}
