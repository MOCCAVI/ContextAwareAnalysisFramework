package org.contextawareframework.transformation.tests;

import org.contextawareframework.transformation.tests.support.TestModels;
import org.contextawareframework.transformation.tests.support.TransformationAssertions;
import org.dataflowanalysis.analysis.dsl.AnalysisConstraint;
import org.dataflowanalysis.contextawareframework.transformation.label.AssignmentLabels;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.contextawareframework.transformation.DFDRemoveContext;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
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
    @MethodSource("org.contextawareframework.transformation.tests.support.TestModels#examplesWithExpectedViolations")
    public void testRoundTripKeepsExpectedViolations(DFDExampleModelResult example) {
        DataFlowDiagramAndDictionary restored = assertRoundTripRestoresLabels(TestModels.loadExampleModel(example), false);

        // the restored DFD must give the same violations as the original one
        AnalysisConstraint constraint = example.getDSLConstraints().getFirst();
        TransformationAssertions.assertExpectedViolations(example, constraint.findViolations(TestModels.analyze(restored)));
    }

    /**
     * Transforms a TUHH model into a context DFD and back. The restored DFD must have exactly its original labels.
     *
     * @param modelName the TUHH variant, e.g. {@code sqshq_18}
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.support.TestModels#tuhhModels")
    public void testTuhhRoundTripRestoresLabels(String modelName) {
        assertRoundTripRestoresLabels(TestModels.loadTuhhModel(modelName), false);
    }

    /**
     * Transforms an example model together with the labels of its behaviors into a context DFD and back. The
     * restored DFD must have its original labels and the normal analysis must still find the expected violations.
     *
     * @param example the example model
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.support.TestModels#examplesWithExpectedViolations")
    public void testRoundTripWithBehaviorsKeepsExpectedViolations(DFDExampleModelResult example) {
        DataFlowDiagramAndDictionary restored = assertRoundTripRestoresLabels(TestModels.loadExampleModel(example), true);

        AnalysisConstraint constraint = example.getDSLConstraints().getFirst();
        TransformationAssertions.assertExpectedViolations(example, constraint.findViolations(TestModels.analyze(restored)));
    }

    /**
     * Transforms a TUHH model together with the labels of its behaviors into a context DFD and back. The restored
     * DFD must have exactly its original labels.
     *
     * @param modelName the TUHH variant, e.g. {@code sqshq_18}
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.support.TestModels#tuhhModels")
    public void testTuhhRoundTripWithBehaviorsRestoresLabels(String modelName) {
        assertRoundTripRestoresLabels(TestModels.loadTuhhModel(modelName), true);
    }

    // Transforms a model into a context DFD and back, and checks that every node and behavior has exactly its original labels again
    private DataFlowDiagramAndDictionary assertRoundTripRestoresLabels(DataFlowDiagramAndDictionary model,
            boolean includeBehaviors) {
        // remember the original labels, because the transformation removes them in place
        Map<String, Set<String>> originalLabels = RoundTripTest.labelIdsByNodeId(model.dataFlowDiagram());
        Map<String, Set<String>> originalBehaviorLabels = RoundTripTest.behaviorLabelIds(model.dataDictionary());

        // transform into a context DFD
        ContextDataFlowDiagramUtil contextDFD = TestModels.transform(model, includeBehaviors);
        TransformationAssertions.assertLabelsRemoved(contextDFD);
        if (includeBehaviors) {
            TransformationAssertions.assertBehaviorLabelsRemoved(contextDFD);
        }

        // transform back into a DFD with labels
        DataFlowDiagramAndDictionary restored = removeContext.retransformToOriginalDFD(contextDFD);
        assertSame(model, restored, "The given model should be restored, not a copy");

        // every node and behavior must have exactly its original labels again
        assertEquals(originalLabels, RoundTripTest.labelIdsByNodeId(restored.dataFlowDiagram()));
        assertEquals(originalBehaviorLabels, RoundTripTest.behaviorLabelIds(restored.dataDictionary()));
        return restored;
    }

    // Collects for each node of a DFD the IDs of its labels.
    private static Map<String, Set<String>> labelIdsByNodeId(DataFlowDiagram dfd) {
        return dfd.getNodes().stream()
                .collect(Collectors.toMap(Node::getId, node -> node.getProperties().stream()
                        .map(Label::getId)
                        .collect(Collectors.toSet())));
    }

    // Collects the IDs of the labels that the assignments of the behaviors set or unset; labels that are always set are collected per output pin, because they may be restored into another assignment of the pin
    private static Map<String, Set<String>> behaviorLabelIds(DataDictionary dd) {
        return dd.getBehavior().stream()
                .flatMap(behavior -> behavior.getAssignment().stream())
                .collect(Collectors.groupingBy(assignment -> AssignmentLabels.isUnconditional(assignment)
                                ? "pin " + assignment.getOutputPin().getId()
                                : "assignment " + assignment.getId(),
                        Collectors.flatMapping(assignment -> AssignmentLabels.outputLabels(assignment).stream().map(Label::getId),
                                Collectors.toSet())));
    }
}
