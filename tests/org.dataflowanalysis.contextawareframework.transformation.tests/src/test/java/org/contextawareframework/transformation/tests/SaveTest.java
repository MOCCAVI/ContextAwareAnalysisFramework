package org.contextawareframework.transformation.tests;

import org.dataflowanalysis.analysis.dsl.AnalysisConstraint;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDNodeContextApplication;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.contextawareframework.transformation.DFDSaveContext;
import org.dataflowanalysis.contextawareframework.transformation.DFDModel;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.contextawareframework.transformation.tests.TransformationAssertions.assertExpectedViolations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests saving context DFDs with {@link DFDSaveContext#save}, and the saved transformed example models in the
 * transformation test models project.
 */
public class SaveTest {

    // a new empty folder for every test, deleted afterwards
    @TempDir
    private Path folder;

    /**
     * Saves a transformed example model and loads it again. The loaded model must equal the saved one, and the
     * context-aware analysis of it must find the expected violations.
     *
     * @param example the example model
     * @throws IOException if a file cannot be written
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.TestModels#examplesWithExpectedViolations")
    public void testSavedModelKeepsExpectedViolations(DFDExampleModelResult example) throws IOException {
        ContextDataFlowDiagramUtil loaded = assertSavedModelCanBeLoaded(TestModels.loadExampleModel(example));

        AnalysisConstraint constraint = example.getDSLConstraints().getFirst();
        Context context = loaded.getContexts().getFirst();
        assertExpectedViolations(example, constraint.findViolations(TestModels.analyzeWithContext(loaded, context)));
    }

    /**
     * Saves a transformed TUHH model and loads it again. The loaded model must equal the saved one.
     *
     * @param modelName the TUHH variant, e.g. {@code sqshq_18}
     * @throws IOException if a file cannot be written
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.TestModels#tuhhModels")
    public void testTuhhSavedModelCanBeLoaded(String modelName) throws IOException {
        assertSavedModelCanBeLoaded(TestModels.loadTuhhModel(modelName));
    }

    /**
     * Saves a transformed example model and compares the files with the saved transformed model in the
     * transformation test models project. A difference means that the output of the transformation changed; if
     * that is on purpose, run {@link TransformedModelGenerator} again.
     *
     * @param example the example model
     * @throws IOException if a file cannot be written or read
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.TestModels#examplesWithExpectedViolations")
    public void testSavedFilesMatchTestModels(DFDExampleModelResult example) throws IOException {
        TestModels.save(TestModels.transform(TestModels.loadExampleModel(example)), folder);

        ContextDataFlowDiagramUtil testModel = TestModels.loadTransformedModel(example);
        List<Resource> testModelResources = List.of(testModel.getDfd().eResource(), testModel.getDd().eResource(),
                testModel.getContexts().getFirst().eResource());

        for (Resource expected : testModelResources) {
            String fileName = expected.getURI().lastSegment();
            assertEquals(readFile(expected), Files.readString(folder.resolve(fileName)),
                    fileName + " differs from the test model, run TransformedModelGenerator if the change is wanted");
        }
    }

    /**
     * Runs the context-aware analysis on the saved transformed model of an example, loaded by its file paths like
     * any other context-aware model. It must find the expected violations.
     *
     * @param example the example model
     */
    @ParameterizedTest
    @MethodSource("org.contextawareframework.transformation.tests.TestModels#examplesWithExpectedViolations")
    public void testTestModelFindsExpectedViolations(DFDExampleModelResult example) {
        AnalysisConstraint constraint = example.getDSLConstraints().getFirst();
        assertExpectedViolations(example, constraint.findViolations(TestModels.analyzeTransformedModel(example)));
    }

    /**
     * Transforms a model, saves it into the temporary folder and loads it again. Checks that all files were written,
     * that the loaded model equals the saved one and that the context references the nodes of the saved DFD.
     *
     * @param model the model to transform; it is modified in place
     * @return the loaded model
     * @throws IOException if a file cannot be written
     */
    private ContextDataFlowDiagramUtil assertSavedModelCanBeLoaded(DFDModel model) throws IOException {
        ContextDataFlowDiagramUtil contextDFD = TestModels.transform(model);
        TestModels.save(contextDFD, folder);

        for (String fileName : List.of(DFDSaveContext.DATA_FLOW_DIAGRAM_FILE, DFDSaveContext.DATA_DICTIONARY_FILE,
                DFDSaveContext.CONTEXT_FILE)) {
            assertTrue(Files.isRegularFile(folder.resolve(fileName)), fileName + " should have been saved");
        }

        ContextDataFlowDiagramUtil loaded = TestModels.loadSavedModel(folder);
        Context context = contextDFD.getContexts().getFirst();
        Context loadedContext = loaded.getContexts().getFirst();

        // the files must contain exactly the transformed model
        assertTrue(EcoreUtil.equals(contextDFD.getDfd(), loaded.getDfd()), "The loaded DFD should equal the saved one");
        assertTrue(EcoreUtil.equals(contextDFD.getDd(), loaded.getDd()), "The loaded data dictionary should equal the saved one");
        assertTrue(EcoreUtil.equals(context, loadedContext), "The loaded context should equal the saved one");

        // the context must reference the saved DFD, not the DFD the model was loaded from
        for (var definition : loadedContext.getContextDefinitions()) {
            if (definition instanceof DFDNodeContextApplication nodeApplication) {
                assertSame(loaded.getDfd().eResource(), nodeApplication.getNode().eResource(),
                        "The context should reference the nodes of the saved DFD");
            }
        }
        return loaded;
    }

    /**
     * Reads the file of a loaded resource.
     *
     * @param resource the loaded resource
     * @return the content of its file
     * @throws IOException if the file cannot be read
     */
    private static String readFile(Resource resource) throws IOException {
        // the resource set knows where files of the test models project are, also inside a jar
        try (InputStream input = resource.getResourceSet().getURIConverter().createInputStream(resource.getURI())) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
