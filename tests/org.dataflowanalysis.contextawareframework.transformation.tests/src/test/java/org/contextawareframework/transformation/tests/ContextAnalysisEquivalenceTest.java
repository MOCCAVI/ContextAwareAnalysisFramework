package org.contextawareframework.transformation.tests;

import org.contextawareframework.transformation.tests.support.TestModels;
import org.contextawareframework.transformation.tests.support.TransformationAssertions;
import org.dataflowanalysis.analysis.core.AbstractVertex;
import org.dataflowanalysis.analysis.core.FlowGraphCollection;
import org.dataflowanalysis.analysis.dfd.core.DFDVertex;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Compares the context-aware analysis of transformed DFDs with the normal analysis of the original DFDs.
 */
public class ContextAnalysisEquivalenceTest {

    /**
     * Transforms a TUHH model into a context DFD. The context-aware analysis must give every node the same vertex
     * and data characteristics as the normal analysis of the original model.
     *
     * @param modelName the TUHH variant, e.g. {@code sqshq_18}
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.support.TestModels#tuhhModels")
    public void testTuhhContextAnalysisKeepsCharacteristics(String modelName) {
        ContextAnalysisEquivalenceTest.assertContextAnalysisKeepsCharacteristics(TestModels.loadTuhhModel(modelName), false);
    }

    /**
     * Transforms a TUHH model together with the labels of its behaviors into a context DFD. The context-aware
     * analysis must give every node the same vertex and data characteristics as the normal analysis of the original
     * model.
     *
     * @param modelName the TUHH variant, e.g. {@code sqshq_18}
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.support.TestModels#tuhhModels")
    public void testTuhhContextAnalysisWithBehaviorsKeepsCharacteristics(String modelName) {
        ContextAnalysisEquivalenceTest.assertContextAnalysisKeepsCharacteristics(TestModels.loadTuhhModel(modelName), true);
    }

    // Transforms a model into a context DFD and checks that the context-aware analysis of the context DFD sees the same vertex and data characteristics as the analysis of the original model.
    private static void assertContextAnalysisKeepsCharacteristics(DataFlowDiagramAndDictionary model,
            boolean includeBehaviors) {
        // analyze the original model first, because the transformation removes the labels in place
        FlowGraphCollection originalFlowGraphs = TestModels.analyze(model);
        Map<String, Set<String>> originalVertexCharacteristics = ContextAnalysisEquivalenceTest.vertexCharacteristicsByNodeId(originalFlowGraphs);
        Map<String, Set<String>> originalDataCharacteristics = ContextAnalysisEquivalenceTest.dataCharacteristicsByNodeId(originalFlowGraphs);

        // transform into a context DFD
        ContextDataFlowDiagramUtil contextDFD = TestModels.transform(model, includeBehaviors);
        TransformationAssertions.assertLabelsRemoved(contextDFD);
        if (includeBehaviors) {
            TransformationAssertions.assertBehaviorLabelsRemoved(contextDFD);
        }

        // the context-aware analysis must see the same characteristics as the original analysis
        FlowGraphCollection contextFlowGraphs =
                TestModels.analyzeWithContext(contextDFD, contextDFD.getContexts().getFirst());
        assertEquals(originalVertexCharacteristics, ContextAnalysisEquivalenceTest.vertexCharacteristicsByNodeId(contextFlowGraphs));
        assertEquals(originalDataCharacteristics, ContextAnalysisEquivalenceTest.dataCharacteristicsByNodeId(contextFlowGraphs));
    }

    // Collects for each node in the evaluated flow graphs its vertex characteristics, written as Type.Value
    private static Map<String, Set<String>> vertexCharacteristicsByNodeId(FlowGraphCollection flowGraphs) {
        return flowGraphs.getTransposeFlowGraphs().stream()
                .<AbstractVertex<?>>flatMap(flowGraph -> flowGraph.getVertices().stream())
                .map(DFDVertex.class::cast)
                .collect(Collectors.groupingBy(vertex -> vertex.getReferencedElement().getId(),
                        Collectors.flatMapping(vertex -> vertex.getAllVertexCharacteristics().stream()
                                        .map(characteristic -> characteristic.getTypeName() + "." + characteristic.getValueName()),
                                Collectors.toSet())));
    }

    // Collects for each node in the evaluated flow graphs the characteristics of its incoming data, written as InputPinId:Type.Value
    private static Map<String, Set<String>> dataCharacteristicsByNodeId(FlowGraphCollection flowGraphs) {
        return flowGraphs.getTransposeFlowGraphs().stream()
                .<AbstractVertex<?>>flatMap(flowGraph -> flowGraph.getVertices().stream())
                .map(DFDVertex.class::cast)
                .collect(Collectors.groupingBy(vertex -> vertex.getReferencedElement().getId(),
                        Collectors.flatMapping(vertex -> vertex.getAllDataCharacteristics().stream()
                                        .flatMap(data -> data.getAllCharacteristics().stream()
                                                .map(characteristic -> data.getVariableName() + ":" + characteristic.getTypeName() + "." + characteristic.getValueName())),
                                Collectors.toSet())));
    }
}
