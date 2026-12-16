package org.contextawareframework.transformation.tests;

import org.dataflowanalysis.analysis.dsl.AnalysisConstraint;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.contextawareframework.transformation.DFDModel;
import org.dataflowanalysis.contextawareframework.transformation.DFDRemoveContext;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.contextawareframework.transformation.tests.TransformationAssertions.assertExpectedViolations;
import static org.contextawareframework.transformation.tests.TransformationAssertions.assertLabelsRemoved;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Tests the round trip DFD → context DFD → DFD with {@code DFDAddContext} and {@link DFDRemoveContext}.
 */
public class RoundTripTest {

    private DFDRemoveContext removeContext;

    /**
     * Creates a fresh back-conversion for every test.
     */
    @BeforeEach
    public void setUp() {
        this.removeContext = new DFDRemoveContext();
    }

    /**
     * Transforms an example model into a context DFD and back. The restored DFD must have its original labels and
     * the normal analysis must still find the expected violations.
     *
     * @param example the example model
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.TestModels#examplesWithExpectedViolations")
    public void testRoundTripKeepsExpectedViolations(DFDExampleModelResult example) {
        DFDModel restored = assertRoundTripRestoresLabels(TestModels.loadExampleModel(example));

        // the restored DFD must give the same violations as the original one
        AnalysisConstraint constraint = example.getDSLConstraints().getFirst();
        assertExpectedViolations(example, constraint.findViolations(TestModels.analyze(restored)));
    }

    /**
     * Transforms a TUHH model into a context DFD and back. The restored DFD must have exactly its original labels.
     *
     * @param modelName the TUHH variant, e.g. {@code sqshq_18}
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.TestModels#tuhhModels")
    public void testTuhhRoundTripRestoresLabels(String modelName) {
        assertRoundTripRestoresLabels(TestModels.loadTuhhModel(modelName));
    }

    /**
     * Transforms a model into a context DFD and back, and checks that every node has exactly its original labels again.
     *
     * @param model the model to transform; it is modified in place
     * @return the restored model
     */
    private DFDModel assertRoundTripRestoresLabels(DFDModel model) {
        // remember the original labels, because the transformation removes them in place
        Map<String, Set<String>> originalLabels = labelIdsByNodeId(model.dfd());

        // transform into a context DFD
        ContextDataFlowDiagramUtil contextDFD = TestModels.transform(model);
        assertLabelsRemoved(contextDFD);

        // transform back into a DFD with labels
        DFDModel restored = removeContext.createDataFlowDiagram(contextDFD);
        assertSame(model, restored, "The given model should be restored, not a copy");

        // every node must have exactly its original labels again
        assertEquals(originalLabels, labelIdsByNodeId(restored.dfd()));
        return restored;
    }

    /**
     * Collects for each node of a DFD the IDs of its labels.
     *
     * @param dfd the data flow diagram
     * @return the label IDs per node ID
     */
    private static Map<String, Set<String>> labelIdsByNodeId(DataFlowDiagram dfd) {
        return dfd.getNodes().stream()
                .collect(Collectors.toMap(Node::getId, node -> node.getProperties().stream()
                        .map(Label::getId)
                        .collect(Collectors.toSet())));
    }
}
