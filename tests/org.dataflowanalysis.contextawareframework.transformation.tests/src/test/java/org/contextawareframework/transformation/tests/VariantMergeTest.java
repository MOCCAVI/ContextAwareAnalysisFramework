package org.contextawareframework.transformation.tests;

import org.contextawareframework.transformation.tests.support.TestModels;
import org.contextawareframework.transformation.tests.support.TransformationAssertions;
import org.contextawareframework.transformation.tests.support.TransformedModelGenerator;
import org.dataflowanalysis.analysis.core.AbstractVertex;
import org.dataflowanalysis.analysis.core.FlowGraphCollection;
import org.dataflowanalysis.analysis.dfd.core.DFDVertex;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextValue;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDDataContextApplication;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDNodeContextApplication;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.contextawareframework.transformation.variant.DFDVariantMerger;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests merging variants of a DFD into one context DFD with one context per variant with {@link DFDVariantMerger},
 * using the variants of the TUHH models.
 */
public class VariantMergeTest {
    private static final List<String> JFERRATER_VARIANTS = List.of("jferrater_0", "jferrater_2", "jferrater_7", "jferrater_8");

    // a new empty folder for every test, deleted afterwards
    @TempDir
    private Path folder;

    /**
     * Merges a group of TUHH variants with the same structure. Analyzed with the context of a variant, the merged
     * DFD must give every node the same vertex and data characteristics as the normal analysis of that variant.
     *
     * @param variantNames the variants of the group, e.g. {@code [jferrater_0, jferrater_2, jferrater_7, jferrater_8]}
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.support.TestModels#tuhhVariantGroups")
    public void testTuhhVariantContextsKeepCharacteristics(List<String> variantNames) {
        List<Map<String, Set<String>>> originalCharacteristics = variantNames.stream()
                .map(TestModels::loadTuhhModel)
                .map(model -> VariantMergeTest.characteristicsByNodeName(TestModels.analyze(model), model.dataFlowDiagram()))
                .toList();

        ContextDataFlowDiagramUtil merged = TestModels.mergeTuhhVariants(variantNames);
        assertEquals(variantNames.size(), merged.getContexts().size(), "Each variant should get its own context");
        TransformationAssertions.assertLabelsRemoved(merged);
        TransformationAssertions.assertBehaviorLabelsRemoved(merged);
        VariantMergeTest.assertContextsApplyToMergedModel(merged);

        for (int i = 0; i < variantNames.size(); i++) {
            FlowGraphCollection flowGraphs = TestModels.analyzeWithContext(merged, merged.getContexts().get(i));
            assertEquals(originalCharacteristics.get(i), VariantMergeTest.characteristicsByNodeName(flowGraphs, merged.getDfd()),
                    "The context of " + variantNames.get(i) + " should give the characteristics of the variant");
        }
    }

    /**
     * Loads each context of merged TUHH variants from the catalogue models in the transformation test models
     * project. The analysis must give every node the same vertex and data characteristics as the normal analysis of
     * the variant.
     *
     * @param variantNames the variants of the group, e.g. {@code [jferrater_0, jferrater_2, jferrater_7, jferrater_8]}
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.support.TestModels#tuhhVariantGroups")
    public void testTuhhCatalogueModelsKeepCharacteristics(List<String> variantNames) {
        for (String variantName : variantNames) {
            DataFlowDiagramAndDictionary variant = TestModels.loadTuhhModel(variantName);
            Map<String, Set<String>> originalCharacteristics =
                    VariantMergeTest.characteristicsByNodeName(TestModels.analyze(variant), variant.dataFlowDiagram());

            ContextDataFlowDiagramUtil catalogueModel = TestModels.loadTuhhCatalogueModel(variantNames, variantName);
            FlowGraphCollection flowGraphs = TestModels.analyzeWithContext(catalogueModel, catalogueModel.getContexts().getFirst());
            assertEquals(originalCharacteristics, VariantMergeTest.characteristicsByNodeName(flowGraphs, catalogueModel.getDfd()),
                    "The catalogue context of " + variantName + " should give the characteristics of the variant");
        }
    }

    /**
     * Merges and saves a group of TUHH variants and compares the files with the catalogue models in the
     * transformation test models project. A difference means that the output of the merge changed; if that is on
     * purpose, run {@link TransformedModelGenerator} again.
     *
     * @param variantNames the variants of the group, e.g. {@code [jferrater_0, jferrater_2, jferrater_7, jferrater_8]}
     * @throws IOException if a file cannot be written or read
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.support.TestModels#tuhhVariantGroups")
    public void testSavedTuhhVariantsMatchCatalogueModels(List<String> variantNames) throws IOException {
        TestModels.saveTuhhVariants(TestModels.mergeTuhhVariants(variantNames), variantNames, folder);

        for (int i = 0; i < variantNames.size(); i++) {
            ContextDataFlowDiagramUtil catalogueModel = TestModels.loadTuhhCatalogueModel(variantNames, variantNames.get(i));
            List<Resource> expectedResources = i == 0
                    ? List.of(catalogueModel.getDfd().eResource(), catalogueModel.getDd().eResource(), catalogueModel.getContexts().getFirst().eResource())
                    : List.of(catalogueModel.getContexts().getFirst().eResource());

            for (Resource expected : expectedResources) {
                String fileName = expected.getURI().lastSegment();
                assertEquals(TestModels.readFile(expected), Files.readString(folder.resolve(fileName)),
                        fileName + " differs from the catalogue model, run TransformedModelGenerator if the change is wanted");
            }
        }
    }

    /**
     * Merges the jferrater variants that only differ in their labels. The contexts must contain the security
     * mechanisms of their variants, and the merged data dictionary the labels of all variants.
     */
    @Test
    public void testJferraterVariantsBecomeContexts() {
        ContextDataFlowDiagramUtil merged = TestModels.mergeTuhhVariants(VariantMergeTest.JFERRATER_VARIANTS);
        List<Set<String>> valuesPerContext = merged.getContexts().stream()
                .map(VariantMergeTest::contextValueNames)
                .toList();

        // jferrater_2 authenticates its requests, jferrater_7 and jferrater_8 encrypt their connections
        assertFalse(valuesPerContext.get(0).contains("authenticated_request") || valuesPerContext.get(0).contains("encrypted_connection"));
        assertTrue(valuesPerContext.get(1).contains("authenticated_request"));
        assertTrue(valuesPerContext.get(2).contains("encrypted_connection"));
        assertTrue(valuesPerContext.get(3).contains("encrypted_connection"));

        // the labels of the other variants are added to the data dictionary of the first one
        Set<String> labelNames = merged.getDd().getLabelTypes().stream()
                .flatMap(labelType -> labelType.getLabel().stream())
                .map(Label::getEntityName)
                .collect(Collectors.toSet());
        assertTrue(labelNames.containsAll(Set.of("authenticated_request", "encrypted_connection")));
    }

    /**
     * Variants with another structure cannot be merged, e.g. jferrater_3, which adds an authorization server.
     */
    @Test
    public void testMergeRejectsVariantsWithAnotherStructure() {
        DFDVariantMerger merger = new DFDVariantMerger();
        List<DataFlowDiagramAndDictionary> variants =
                List.of(TestModels.loadTuhhModel("jferrater_0"), TestModels.loadTuhhModel("jferrater_3"));

        assertThrows(IllegalArgumentException.class, () -> merger.merge(variants));
    }

    /**
     * Saves the merged jferrater variants and loads each context again. Every context must be saved into its own
     * file, and the loaded model must give the characteristics of its variant.
     *
     * @throws IOException if a file cannot be written
     */
    @Test
    public void testSavedVariantContextsKeepCharacteristics() throws IOException {
        List<Map<String, Set<String>>> originalCharacteristics = VariantMergeTest.JFERRATER_VARIANTS.stream()
                .map(TestModels::loadTuhhModel)
                .map(model -> VariantMergeTest.characteristicsByNodeName(TestModels.analyze(model), model.dataFlowDiagram()))
                .toList();

        TestModels.save(TestModels.mergeTuhhVariants(VariantMergeTest.JFERRATER_VARIANTS), folder);

        List<String> contextFiles = List.of("diagram.context", "diagram-1.context", "diagram-2.context", "diagram-3.context");
        for (int i = 0; i < contextFiles.size(); i++) {
            assertTrue(Files.isRegularFile(folder.resolve(contextFiles.get(i))), contextFiles.get(i) + " should have been saved");

            ContextDataFlowDiagramUtil loaded = TestModels.loadSavedModel(folder, contextFiles.get(i));
            FlowGraphCollection flowGraphs = TestModels.analyzeWithContext(loaded, loaded.getContexts().getFirst());
            assertEquals(originalCharacteristics.get(i), VariantMergeTest.characteristicsByNodeName(flowGraphs, loaded.getDfd()),
                    contextFiles.get(i) + " should give the characteristics of " + VariantMergeTest.JFERRATER_VARIANTS.get(i));
        }
    }

    // Checks that all contexts apply to the nodes, behaviors and pins of the merged model, not to those of the other variants
    private static void assertContextsApplyToMergedModel(ContextDataFlowDiagramUtil merged) {
        for (Context context : merged.getContexts()) {
            for (var application : context.getContextDefinitions()) {
                if (application instanceof DFDNodeContextApplication nodeApplication) {
                    assertTrue(EcoreUtil.isAncestor(merged.getDfd(), nodeApplication.getNode()));
                } else if (application instanceof DFDDataContextApplication dataApplication) {
                    assertTrue(EcoreUtil.isAncestor(merged.getDd(), dataApplication.getBehavior()));
                    assertTrue(EcoreUtil.isAncestor(dataApplication.getBehavior(), dataApplication.getPin()));
                }
            }
        }
    }

    // Collects the names of all values of a context
    private static Set<String> contextValueNames(Context context) {
        return context.getContextTypes().stream()
                .flatMap(contextType -> contextType.getContextValue().stream())
                .map(ContextValue::getName)
                .collect(Collectors.toSet());
    }

    // Collects for each node in the evaluated flow graphs its vertex characteristics and the characteristics of its incoming data, by names, because the IDs of the variants differ
    private static Map<String, Set<String>> characteristicsByNodeName(FlowGraphCollection flowGraphs, DataFlowDiagram dfd) {
        // the data of an input pin is named after the pin, which is described here by the flows that end at it
        Map<String, String> flowsByInputPinId = dfd.getFlows().stream()
                .collect(Collectors.groupingBy(flow -> flow.getDestinationPin().getId(), Collectors.mapping(
                        flow -> flow.getSourceNode().getEntityName() + " -> " + flow.getEntityName(),
                        Collectors.collectingAndThen(Collectors.toCollection(TreeSet::new), Set::toString))));

        return flowGraphs.getTransposeFlowGraphs().stream()
                .<AbstractVertex<?>>flatMap(flowGraph -> flowGraph.getVertices().stream())
                .map(DFDVertex.class::cast)
                .collect(Collectors.groupingBy(vertex -> vertex.getReferencedElement().getEntityName(),
                        Collectors.flatMapping(vertex -> Stream.concat(
                                vertex.getAllVertexCharacteristics().stream()
                                        .map(characteristic -> "vertex " + characteristic.getTypeName() + "." + characteristic.getValueName()),
                                vertex.getAllDataCharacteristics().stream()
                                        .flatMap(data -> data.getAllCharacteristics().stream()
                                                .map(characteristic -> "data " + flowsByInputPinId.get(data.getVariableName())
                                                        + " " + characteristic.getTypeName() + "." + characteristic.getValueName()))),
                                Collectors.toSet())));
    }
}
