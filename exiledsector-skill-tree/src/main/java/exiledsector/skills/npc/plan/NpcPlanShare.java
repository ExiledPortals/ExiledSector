package exiledsector.skills.npc.plan;

import exiledsector.data.CsvRows;

public record NpcPlanShare(float target, boolean optional, boolean rest) {

    public static final String REST = "rest";
    public static final String OPTIONAL = "optional";
    static final NpcPlanShare REST_SHARE = new NpcPlanShare(0f, false, true);

    public static NpcPlanShare parse(String shareText) {
        String trimmed = shareText.trim();
        if (REST.equals(trimmed)) {
            return REST_SHARE;
        }
        boolean optional = trimmed.endsWith(OPTIONAL);
        String targetText = optional ? trimmed.substring(0, trimmed.length() - OPTIONAL.length()).trim() : trimmed;
        float target = CsvRows.numberOrNaN(targetText);
        if (Float.isNaN(target) || target < 0f || target > 1f) {
            return null;
        }
        return new NpcPlanShare(target, optional, false);
    }
}
