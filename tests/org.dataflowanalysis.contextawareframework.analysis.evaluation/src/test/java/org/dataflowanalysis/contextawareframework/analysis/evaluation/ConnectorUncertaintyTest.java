package org.dataflowanalysis.contextawareframework.analysis.evaluation;

import org.dataflowanalysis.analysis.dfd.core.DFDVertex;
import org.dataflowanalysis.analysis.dsl.constraint.ConstraintDSL;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The atomic connector uncertainty test replaces the flow {@code buyToNonEUDatabase} with a flow to the
 * {@code EUDatabase}.
 * The violation occurs in the default scenario of the uncertainty in the Database Node.
 * <p/>
 * Mirrors dev.abunai.confidentiality.analysis.tests.dfd.ConnectorUncertaintyTest.
 */
@Disabled("Requires DFDFlowContextApplication support in the context-aware analysis, which is not yet implemented")
public class ConnectorUncertaintyTest extends AbunaiDfdTestBase {

    @Test
    public void testResults() {
        var extendedFlowGraphs = exploreUncertainty("DFDConnectorUncertainty", "default");

        assertEquals(2, extendedFlowGraphs.getTransposeFlowGraphs().size(), "Connector uncertainty model should contain two context-aware transpose flow graphs");

        var violations = new ConstraintDSL().ofData()
                .withLabel("Sensitivity", "Personal")
                .neverFlows()
                .toVertex()
                .withCharacteristic("Location", "nonEU")
                .create()
                .findViolations(extendedFlowGraphs);

        logger.info(String.format("Found %d violations", violations.size()));
        violations.forEach(violation -> logger.info(violation));
        assertEquals(1, violations.size(), "Connector uncertainty model should contain one context-aware transpose flow graph with violations");
        assertEquals(1, violations.get(0).getMatchedVertices().size(), "Context-aware transpose flow graph with violation should contain one vertex with violations");
        assertEquals("nonEUDatabase", ((DFDVertex) violations.get(0).getMatchedVertices().get(0)).getReferencedElement().getEntityName(), "Violation should occur in nonEUDatabase");
    }
}