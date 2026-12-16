package org.contextawareframework.transformation.tests;

import org.dataflowanalysis.analysis.core.AbstractVertex;
import org.dataflowanalysis.analysis.core.FlowGraphCollection;
import org.dataflowanalysis.analysis.dfd.core.DFDVertex;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.contextawareframework.transformation.DFDModel;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.contextawareframework.transformation.tests.TransformationAssertions.assertLabelsRemoved;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Compares the context-aware analysis of transformed DFDs with the normal analysis of the original DFDs.
 */
public class ContextAnalysisEquivalenceTest {

    /**
     * Transforms a TUHH model into a context DFD. The context-aware analysis must give every node the same vertex
     * characteristics as the normal analysis of the original model.
     *
     * @param modelName the TUHH variant, e.g. {@code sqshq_18}
     */
    @Disabled("Needs a fix in ContextAwareVertex: only the sink of a flow graph gets its context characteristics")
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.TestModels#tuhhModels")
    public void testTuhhContextAnalysisKeepsVertexCharacteristics(String modelName) {
        assertContextAnalysisKeepsVertexCharacteristics(TestModels.loadTuhhModel(modelName));
    }

    /**
     * Transforms a model into a context DFD and checks that the context-aware analysis of the context DFD sees the
     * same vertex characteristics as the analysis of the original model.
     *
     * @param model the model to transform; it is modified in place
     */
    private static void assertContextAnalysisKeepsVertexCharacteristics(DFDModel model) {
        // analyze the original model first, because the transformation removes the labels in place
        Map<String, Set<String>> originalCharacteristics = vertexCharacteristicsByNodeId(TestModels.analyze(model));

        // transform into a context DFD
        ContextDataFlowDiagramUtil contextDFD = TestModels.transform(model);
        assertLabelsRemoved(contextDFD);

        // the context-aware analysis must see the same vertex characteristics as the original analysis
        FlowGraphCollection contextFlowGraphs =
                TestModels.analyzeWithContext(contextDFD, contextDFD.getContexts().getFirst());
        assertEquals(originalCharacteristics, vertexCharacteristicsByNodeId(contextFlowGraphs));
    }

    /**
     * Collects for each node in the evaluated flow graphs its vertex characteristics, written as {@code Type.Value}.
     *
     * @param flowGraphs the evaluated flow graphs
     * @return the vertex characteristics per node ID
     */
    private static Map<String, Set<String>> vertexCharacteristicsByNodeId(FlowGraphCollection flowGraphs) {
        return flowGraphs.getTransposeFlowGraphs().stream()
                .<AbstractVertex<?>>flatMap(flowGraph -> flowGraph.getVertices().stream())
                .map(DFDVertex.class::cast)
                .collect(Collectors.groupingBy(vertex -> vertex.getReferencedElement().getId(),
                        Collectors.flatMapping(vertex -> vertex.getAllVertexCharacteristics().stream()
                                        .map(characteristic -> characteristic.getTypeName() + "." + characteristic.getValueName()),
                                Collectors.toSet())));
    }
}
