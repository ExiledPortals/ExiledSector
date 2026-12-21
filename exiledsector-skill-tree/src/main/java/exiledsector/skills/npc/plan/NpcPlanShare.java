package exiledsector.skills.npc.plan;

import exiledsector.data.CsvRows;

public record NpcPlanShare(float min, float max, boolean rest) {

    public static final String REST = "rest";
    static final String RANGE_SEPARATOR = "-";
    static final NpcPlanShare REST_SHARE = new NpcPlanShare(0f, 1f, true);

    public static NpcPlanShare parse(String shareText) {
        String trimmed = shareText.trim();
        if (REST.equals(trimmed)) {
            return REST_SHARE;
        }
        int separator = trimmed.indexOf(RANGE_SEPARATOR);
        float min = CsvRows.numberOrNaN(separator < 0 ? trimmed : trimmed.substring(0, separator).trim());
        float max = separator < 0 ? min : CsvRows.numberOrNaN(trimmed.substring(separator + 1).trim());
        if (Float.isNaN(min) || Float.isNaN(max) || min < 0f || max > 1f || min > max) {
            return null;
        }
        return new NpcPlanShare(min, max, false);
    }
}
