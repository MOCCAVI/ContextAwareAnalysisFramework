package org.dataflowanalysis.contextawareframework.analysis.evaluation;

import dev.abunai.confidentiality.analysis.testmodels.Activator;
import org.apache.log4j.Logger;
import org.dataflowanalysis.analysis.core.AbstractVertex;
import org.dataflowanalysis.analysis.core.DataCharacteristic;
import org.dataflowanalysis.analysis.dfd.core.DFDCharacteristicValue;
import org.dataflowanalysis.analysis.dfd.core.DFDVertex;
import org.dataflowanalysis.analysis.dsl.constraint.ConstraintDSL;
import org.dataflowanalysis.analysis.utils.LoggerManager;
import org.dataflowanalysis.contextawareframework.abunai2context.Abunai2Context;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysis;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class Abunai2ContextTest {
    private final Logger logger = LoggerManager.getLogger(Abunai2ContextTest.class);

    @Test
    public void test() {
        Abunai2Context converter = new Abunai2Context();
        ContextAwareDataFlowAnalysis analysis = converter.buildDataFlowAnalysis(Activator.class,
                "dev.abunai.confidentiality.analysis.testmodels",
                "models/dfd/UncertainOnlineShopDFDsimple/onlineshop.dataflowdiagram",
                "models/dfd/UncertainOnlineShopDFDsimple/onlineshop.datadictionary",
                "models/dfd/UncertainOnlineShopDFDsimple/onlineshop.uncertainty");
        analysis.initializeAnalysis();

        var flowGraphs = analysis.findFlowGraphs();
        var extendedFlowGraphs = flowGraphs.exploreContext();
        extendedFlowGraphs.evaluate();

        assertEquals(4, extendedFlowGraphs.getTransposeFlowGraphs().size(), "Online shop model should contain four extended transpose flow graphs");
        assertEquals(7, extendedFlowGraphs.getTransposeFlowGraphs().get(0).getVertices().size(), "First transpose flow graph should have seven elements");
        assertEquals(7, extendedFlowGraphs.getTransposeFlowGraphs().get(1).getVertices().size(), "Second transpose flow graph should have seven elements");
        assertEquals(3, extendedFlowGraphs.getTransposeFlowGraphs().get(2).getVertices().size(), "Third transpose flow graph should have three elements");
        assertEquals(3, extendedFlowGraphs.getTransposeFlowGraphs().get(3).getVertices().size(), "Fourth transpose flow graph should have three elements");

        var violations = new ConstraintDSL().ofData()
                .withLabel("Sensitivity", "Personal")
                .neverFlows()
                .toVertex()
                .withCharacteristic("Location", "nonEU")
                .create()
                .findViolations(extendedFlowGraphs);

        logger.info(String.format("Found %d violations", violations.size()));
        violations.forEach((violation) -> logger.info(violation));
        assertEquals(1, violations.size(), "Online shop model should contain one transpose flow graph with violations");
        assertEquals(1, violations.get(0).getMatchedVertices().size(), "Transpose flow graph with violation should contain one vertex with violations");
        assertEquals("Database", ((DFDVertex) violations.get(0).getMatchedVertices().get(0)).getReferencedElement().getEntityName(), "Violation should occur in Database");
    }
}
