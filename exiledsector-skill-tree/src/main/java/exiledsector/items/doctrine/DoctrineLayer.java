package exiledsector.items.doctrine;

import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTree;
import exiledsector.skills.radius.NodeRadiusCache;

import java.util.Map;

public final class DoctrineLayer {

    static final DoctrineLayer NONE = new DoctrineLayer(null, null, Map.of(), Map.of(), Stamp.NEVER, null);

    record Stamp(int dataRevision, int archiveGeneration, NodeRadiusCache radii) {

        static final Stamp NEVER = new Stamp(Integer.MIN_VALUE, Integer.MIN_VALUE, null);

        static Stamp of(ShipSkillData data) {
            return new Stamp(data.revision(), DoctrineArchives.generation(), SkillTree.radii());
        }

        boolean isCurrentFor(ShipSkillData data) {
            return dataRevision == data.revision() && archiveGeneration == DoctrineArchives.generation() && radii == SkillTree.radii();
        }
    }

    private final String socketNodeId;
    private final DoctrineArchiveDefinition archive;
    private final Map<String, DoctrineRewrite> rewritesByNodeId;
    private final Map<String, String> copyPartnerIds;
    private final Stamp stamp;
    private final Object factsFingerprint;

    DoctrineLayer(String socketNodeId, DoctrineArchiveDefinition archive, Map<String, DoctrineRewrite> rewritesByNodeId, Map<String, String> copyPartnerIds,
                  Stamp stamp, Object factsFingerprint) {
        this.socketNodeId = socketNodeId;
        this.archive = archive;
        this.rewritesByNodeId = Map.copyOf(rewritesByNodeId);
        this.copyPartnerIds = Map.copyOf(copyPartnerIds);
        this.stamp = stamp;
        this.factsFingerprint = factsFingerprint;
    }

    static DoctrineLayer empty(ShipSkillData data) {
        return new DoctrineLayer(null, null, Map.of(), Map.of(), Stamp.of(data), null);
    }

    boolean isCurrentFor(ShipSkillData data) {
        return stamp.isCurrentFor(data);
    }

    Object factsFingerprint() {
        return factsFingerprint;
    }

    public boolean isEmpty() {
        return socketNodeId == null;
    }

    public String socketNodeId() {
        return socketNodeId;
    }

    public DoctrineArchiveDefinition archive() {
        return archive;
    }

    public DoctrineRewrite rewrite(String nodeId) {
        return nodeId == null ? null : rewritesByNodeId.get(nodeId);
    }

    public Map<String, DoctrineRewrite> rewrites() {
        return rewritesByNodeId;
    }

    public String copyPartner(String nodeId) {
        return nodeId == null ? null : copyPartnerIds.get(nodeId);
    }
}
