package exiledsector.charts.atlas;

import java.util.List;

public record AtlasNode(AtlasCell cell, boolean isVoid, String regionId, String layoutId, List<String> anomalyIds, String specialId,
                        String infestationId) {

    public AtlasNode {
        anomalyIds = anomalyIds == null ? List.of() : List.copyOf(anomalyIds);
    }

    public boolean isOrigin() {
        return cell.equals(AtlasCell.ORIGIN);
    }
}
