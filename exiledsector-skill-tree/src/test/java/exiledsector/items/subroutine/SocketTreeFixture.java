package exiledsector.items.subroutine;

import exiledsector.MockSector;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.subroutine.doctrine.DoctrineArchives;
import exiledsector.items.subroutine.doctrine.DoctrineOverrides;
import exiledsector.skills.NodeGrants;
import exiledsector.skills.SkillTree;
import exiledsector.skills.TestTrees;
import exiledsector.skills.radius.NodeRadii;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

public class SocketTreeFixture implements BeforeEachCallback, AfterEachCallback {

    private MockSector mockSector;

    @Override
    public void beforeEach(ExtensionContext context) throws Exception {
        mockSector = new MockSector();
        SkillTree.clear();
        TestTrees.standardRadii();
    }

    @Override
    public void afterEach(ExtensionContext context) {
        NodeGrants.install(null);
        DoctrineOverrides.clearCache();
        RadiusUniques.clearCache();
        DoctrineArchives.clear();
        UniqueSubroutineRadii.clear();
        ItemDefinitions.clear();
        ItemModifiers.clear();
        SkillTree.clear();
        NodeRadii.reset();
        mockSector.close();
    }
}
