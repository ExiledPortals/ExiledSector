package exiledsector.ui.node;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConnectorKindTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "both ends allocated on the template, true, true, true, GLOW",
            "both ends allocated off the template, true, false, false, GLOW",
            "between two template nodes, false, true, true, TEMPLATE",
            "leaving the template from its start, false, true, false, DULL",
            "leaving the template from its end, false, false, true, DULL",
            "off the template, false, false, false, DULL"
    })
    void anEdgeGlowsOnceAllocatedIsGreenBetweenTemplateNodesAndIsDullOtherwise(String situation, boolean bothAllocated, boolean fromInTemplate,
                                                                              boolean toInTemplate, ConnectorKind expected) {
        assertEquals(expected, ConnectorKind.of(bothAllocated, fromInTemplate, toInTemplate));
    }
}
