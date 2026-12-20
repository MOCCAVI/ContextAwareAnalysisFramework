package org.contextawareframework.transformation.tests;

import org.contextawareframework.transformation.tests.support.TestModels;
import org.dataflowanalysis.analysis.core.FlowGraphCollection;
import org.dataflowanalysis.analysis.dsl.AnalysisConstraint;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.contextawareframework.transformation.variant.ContextVariantGenerator;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.OnlineShopResult;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the exploration of unbound context types, created with
 * {@link ContextVariantGenerator#unbindContextTypes}, by the context-aware analysis.
 */
public class ContextExplorationTest {

    /**
     * Unbinds the Location of the transformed OnlineShop. The analysis must explore both values for User and Database,
     * and find the violation in every explored flow graph in which the Database is nonEU.
     */
    @Test
    public void testUnboundLocationIsExplored() {
        DFDExampleModelResult example = new OnlineShopResult();
        ContextDataFlowDiagramUtil contextDFD = TestModels.transform(TestModels.loadExampleModel(example));
        Context bound = contextDFD.getContexts().getFirst();

        Context unbound = new ContextVariantGenerator().unbindContextTypes(bound, Set.of("Location"));
        assertTrue(unbound.getContextBindings().isEmpty(), "Location should have no bindings anymore");
        assertEquals(2, bound.getContextBindings().size(), "The bound context should stay unchanged");

        FlowGraphCollection flowGraphs = TestModels.analyzeWithContext(contextDFD, bound);
        FlowGraphCollection exploredFlowGraphs = TestModels.analyzeExploringContext(contextDFD, unbound);

        // User and Database are both unbound and Location has 2 values, so every flow graph is copied 2 * 2 times
        assertEquals(flowGraphs.getTransposeFlowGraphs().size() * 4, exploredFlowGraphs.getTransposeFlowGraphs().size());

        // the Database is nonEU in two of the four copies of the flow graph with personal data
        AnalysisConstraint constraint = example.getDSLConstraints().getFirst();
        assertEquals(1, constraint.findViolations(flowGraphs).size());
        assertEquals(2, constraint.findViolations(exploredFlowGraphs).size());
    }
}
