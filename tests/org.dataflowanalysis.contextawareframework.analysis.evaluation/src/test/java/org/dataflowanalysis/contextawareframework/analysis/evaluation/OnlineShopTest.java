package org.dataflowanalysis.contextawareframework.analysis.evaluation;

import org.dataflowanalysis.analysis.dsl.constraint.ConstraintDSL;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * The online shop uncertainty model combines an external and an interface uncertainty source.
 * <p/>
 * Mirrors dev.abunai.confidentiality.analysis.tests.dfd.OnlineShopTest (smoke test).
 */
@Disabled("Requires DFDFlowContextApplication support in the context-aware analysis, which is not yet implemented (interface uncertainty source)")
public class OnlineShopTest extends AbunaiDfdTestBase {

    @Test
    public void testAnalysis() {
        var extendedFlowGraphs = exploreUncertainty("UncertainOnlineShopDFD", "onlineshop");

        var violations = new ConstraintDSL().ofData()
                .withLabel("Sensitivity", "Personal")
                .neverFlows()
                .toVertex()
                .withCharacteristic("Location", "nonEU")
                .create()
                .findViolations(extendedFlowGraphs);

        logger.info(String.format("Found %d violations", violations.size()));
        violations.forEach(violation -> logger.info(violation));
        assertFalse(violations.isEmpty(), "Online shop model should contain at least one context-aware transpose flow graph with violations");
    }
}