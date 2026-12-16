package org.contextawareframework.transformation.tests;

import org.dataflowanalysis.analysis.core.AbstractVertex;
import org.dataflowanalysis.analysis.dsl.result.DSLResult;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.examplemodels.results.ExpectedViolation;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Assertions shared by the transformation tests.
 */
public final class TransformationAssertions {

    /**
     * Only static helpers, no instances.
     */
    private TransformationAssertions() {
    }

    /**
     * Checks that the transformation moved all node labels into the context.
     *
     * @param contextDFD the transformed DFD
     */
    public static void assertLabelsRemoved(ContextDataFlowDiagramUtil contextDFD) {
        assertTrue(contextDFD.getDfd().getNodes().stream().allMatch(node -> node.getProperties().isEmpty()),
                "All node labels should have been moved into the context");
    }

    /**
     * Checks that the found violations are exactly the expected violations of the example model.
     * Violations are compared by the ID of the violating node, not by the flow graph index,
     * because the context-aware analysis may order its flow graphs differently.
     *
     * @param example    the example model that defines the expected violations
     * @param violations the violations found by the analysis
     */
    public static void assertExpectedViolations(DFDExampleModelResult example, List<DSLResult> violations) {
        // collect the violating vertices of all flow graphs
        List<AbstractVertex<?>> violatingVertices = violations.stream()
                .<AbstractVertex<?>>flatMap(result -> result.getMatchedVertices().stream())
                .toList();

        // every expected violation must be found (nothing missing)
        for (ExpectedViolation expected : example.getExpectedViolations()) {
            assertTrue(violatingVertices.stream().anyMatch(vertex -> expected.getIdentifier().matches(vertex)),
                    "Missing expected violation: " + expected);
        }

        // every found violation must be expected (nothing extra)
        for (AbstractVertex<?> vertex : violatingVertices) {
            assertTrue(example.getExpectedViolations().stream()
                            .anyMatch(expected -> expected.getIdentifier().matches(vertex)),
                    "Unexpected violation at " + vertex);
        }
    }
}
