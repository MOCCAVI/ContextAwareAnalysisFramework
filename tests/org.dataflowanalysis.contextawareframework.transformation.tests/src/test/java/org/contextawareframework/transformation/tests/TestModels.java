package org.contextawareframework.transformation.tests;

import org.dataflowanalysis.analysis.core.FlowGraphCollection;
import org.dataflowanalysis.analysis.dfd.DFDConfidentialityAnalysis;
import org.dataflowanalysis.analysis.dfd.DFDDataFlowAnalysisBuilder;
import org.dataflowanalysis.analysis.dfd.resource.DFDModelResourceProvider;
import org.dataflowanalysis.analysis.dfd.resource.DFDResourceProvider;
import org.dataflowanalysis.analysis.dfd.resource.DFDURIResourceProvider;
import org.dataflowanalysis.analysis.utils.ResourceUtils;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysis;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysisBuilder;
import org.dataflowanalysis.contextawareframework.analysis.core.ContextAwareFlowGraphCollection;
import org.dataflowanalysis.contextawareframework.analysis.resource.URIContextAwareResourceProvider;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.contextawareframework.transformation.ContextLabelFinder;
import org.dataflowanalysis.contextawareframework.transformation.ContextVariantGenerator;
import org.dataflowanalysis.contextawareframework.transformation.DFDAddContext;
import org.dataflowanalysis.contextawareframework.transformation.DFDSaveContext;
import org.dataflowanalysis.contextawareframework.transformation.ContextLabelApplication;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.examplemodels.Activator;
import org.dataflowanalysis.examplemodels.TuhhModels;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.IFHospitalViolationResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.OnlineShopResult;
import org.eclipse.core.runtime.Plugin;
import org.eclipse.emf.common.util.URI;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Loads, transforms and analyzes the DataFlowAnalysis example models for the transformation tests.
 */
public final class TestModels {
    // all models are loaded from the DataFlowAnalysis example models project
    private static final String EXAMPLE_MODELS_PROJECT = "org.dataflowanalysis.examplemodels";
    private static final String TUHH_LOCATION = "scenarios/dfd/TUHH-Models";

    // the saved transformed example models, one folder per model
    private static final String TRANSFORMED_MODELS_PROJECT =
            "org.dataflowanalysis.contextawareframework.transformation.testmodels";
    private static final Class<? extends Plugin> TRANSFORMED_MODELS_ACTIVATOR =
            org.dataflowanalysis.contextawareframework.transformation.testmodels.Activator.class;
    private static final String TRANSFORMED_MODELS_LOCATION = "models";

    private TestModels() {
    }

    /**
     * Example models with a constraint and expected violations.
     *
     * @return the example models
     */
    public static Stream<DFDExampleModelResult> examplesWithExpectedViolations() {
        return Stream.of(new OnlineShopResult(), new IFHospitalViolationResult());
    }

    /**
     * All variants of the TUHH microservice models, named like {@code sqshq_18}.
     *
     * @return the variant names, sorted
     */
    public static Stream<String> tuhhModels() {
        return TuhhModels.getTuhhModels().entrySet().stream()
                .flatMap(entry -> entry.getValue().stream().map(variant -> entry.getKey() + "_" + variant))
                .sorted();
    }

    /**
     * Loads the data flow diagram and data dictionary of an example model.
     *
     * @param example the example model to load
     * @return the loaded model
     */
    public static DataFlowDiagramAndDictionary loadExampleModel(DFDExampleModelResult example) {
        return TestModels.loadModel(example.getDataFlowDiagram(), example.getDataDictionary());
    }

    /**
     * Loads a variant of the TUHH microservice models.
     *
     * @param modelName the name of the variant, e.g. {@code sqshq_18}
     * @return the loaded model
     */
    public static DataFlowDiagramAndDictionary loadTuhhModel(String modelName) {
        // e.g. sqshq_18 lies in TUHH-Models/sqshq/
        String repository = modelName.substring(0, modelName.lastIndexOf('_'));
        String path = TestModels.TUHH_LOCATION + "/" + repository + "/" + modelName;
        return TestModels.loadModel(path + ".dataflowdiagram", path + ".datadictionary");
    }

    /**
     * Transforms a model into a context DFD, moving all node labels into one context.
     *
     * @param model the model to transform; it is modified in place
     * @return the context DFD
     */
    public static ContextDataFlowDiagramUtil transform(DataFlowDiagramAndDictionary model) {
        return TestModels.transform(model, false);
    }

    /**
     * Transforms a model into a context DFD, moving all node labels into one context, and with
     * {@code includeBehaviors} also the labels that the behaviors always set.
     *
     * @param model            the model to transform; it is modified in place
     * @param includeBehaviors whether the labels of the behaviors are moved as well
     * @return the context DFD
     */
    public static ContextDataFlowDiagramUtil transform(DataFlowDiagramAndDictionary model, boolean includeBehaviors) {
        List<ContextLabelApplication> applications =
                new ContextLabelFinder().findContextLabelApplications(model, includeBehaviors);
        return new DFDAddContext().createContextDataFlowDiagram(model, applications);
    }

    /**
     * Saves a context DFD into a folder with {@link DFDSaveContext#save(ContextDataFlowDiagramUtil, URI)}.
     *
     * @param contextDFD the context DFD to save
     * @param folder     the folder to save into
     * @throws IOException if a file cannot be written
     */
    public static void save(ContextDataFlowDiagramUtil contextDFD, Path folder) throws IOException {
        new DFDSaveContext().save(contextDFD, URI.createFileURI(folder.toAbsolutePath().normalize().toString()));
    }

    /**
     * Loads a context DFD that was saved into a folder.
     *
     * @param folder the folder with the saved files
     * @return the loaded model with its first context
     */
    public static ContextDataFlowDiagramUtil loadSavedModel(Path folder) {
        URI folderUri = URI.createFileURI(folder.toAbsolutePath().normalize().toString());
        return TestModels.loadContextModel(new URIContextAwareResourceProvider(
                folderUri.appendSegment(DFDSaveContext.DATA_FLOW_DIAGRAM_FILE),
                folderUri.appendSegment(DFDSaveContext.DATA_DICTIONARY_FILE),
                folderUri.appendSegment(DFDSaveContext.CONTEXT_FILE)), TestModels.EXAMPLE_MODELS_PROJECT, Activator.class);
    }

    /**
     * Loads the saved transformed model of an example from the transformation test models project.
     *
     * @param example the example model whose transformed model is loaded
     * @return the loaded model with its context
     */
    public static ContextDataFlowDiagramUtil loadTransformedModel(DFDExampleModelResult example) {
        return TestModels.loadContextModel(new URIContextAwareResourceProvider(
                ResourceUtils.createRelativePluginURI(TestModels.transformedModelPath(example, DFDSaveContext.DATA_FLOW_DIAGRAM_FILE),
                        TestModels.TRANSFORMED_MODELS_PROJECT),
                ResourceUtils.createRelativePluginURI(TestModels.transformedModelPath(example, DFDSaveContext.DATA_DICTIONARY_FILE),
                        TestModels.TRANSFORMED_MODELS_PROJECT),
                ResourceUtils.createRelativePluginURI(TestModels.transformedModelPath(example, DFDSaveContext.CONTEXT_FILE),
                        TestModels.TRANSFORMED_MODELS_PROJECT)), TestModels.TRANSFORMED_MODELS_PROJECT, TestModels.TRANSFORMED_MODELS_ACTIVATOR);
    }

    /**
     * Runs the context-aware analysis on the saved transformed model of an example, given by its file paths in the
     * transformation test models project, the same way as any other context-aware model.
     *
     * @param example the example model whose transformed model is analyzed
     * @return the evaluated flow graphs
     */
    public static FlowGraphCollection analyzeTransformedModel(DFDExampleModelResult example) {
        ContextAwareDataFlowAnalysis analysis = new ContextAwareDataFlowAnalysisBuilder().standalone()
                .modelProjectName(TestModels.TRANSFORMED_MODELS_PROJECT)
                .usePluginActivator(TestModels.TRANSFORMED_MODELS_ACTIVATOR)
                .useDataFlowDiagram(TestModels.transformedModelPath(example, DFDSaveContext.DATA_FLOW_DIAGRAM_FILE))
                .useDataDictionary(TestModels.transformedModelPath(example, DFDSaveContext.DATA_DICTIONARY_FILE))
                .useContext(TestModels.transformedModelPath(example, DFDSaveContext.CONTEXT_FILE))
                .build();

        analysis.initializeAnalysis();

        FlowGraphCollection flowGraphs = analysis.findFlowGraphs();
        flowGraphs.evaluate();
        return flowGraphs;
    }

    /**
     * Runs the normal DFD analysis on a DFD with labels.
     *
     * @param model the DFD and data dictionary to analyze
     * @return the evaluated flow graphs
     */
    public static FlowGraphCollection analyze(DataFlowDiagramAndDictionary model) {
        DFDConfidentialityAnalysis analysis = TestModels.buildAnalysis(new DFDModelResourceProvider(model.dataDictionary(), model.dataFlowDiagram()));

        analysis.initializeAnalysis();

        FlowGraphCollection flowGraphs = analysis.findFlowGraphs();
        flowGraphs.evaluate();
        return flowGraphs;
    }

    /**
     * Runs the context-aware analysis on a transformed DFD with the given context.
     *
     * @param contextDFD the transformed DFD
     * @param context    the context to analyze the DFD with
     * @return the evaluated flow graphs
     */
    public static FlowGraphCollection analyzeWithContext(ContextDataFlowDiagramUtil contextDFD, Context context) {
        FlowGraphCollection flowGraphs = TestModels.initializeContextAnalysis(contextDFD, context).findFlowGraphs();
        flowGraphs.evaluate();
        return flowGraphs;
    }

    /**
     * Runs the context-aware analysis on a transformed DFD with the given context, and explores the values of its
     * unbound context types.
     *
     * @param contextDFD the transformed DFD
     * @param context    the context to analyze the DFD with, e.g. with context types unbound by
     *                   {@link ContextVariantGenerator#unbindContextTypes}
     * @return the evaluated flow graphs, one copy of each flow graph per combination of explored context values
     */
    public static FlowGraphCollection analyzeExploringContext(ContextDataFlowDiagramUtil contextDFD, Context context) {
        ContextAwareFlowGraphCollection flowGraphs = TestModels.initializeContextAnalysis(contextDFD, context).findFlowGraphs()
                .exploreContext();
        flowGraphs.evaluate();
        return flowGraphs;
    }

    // Builds and initializes the context-aware analysis for a transformed DFD with the given context
    private static ContextAwareDataFlowAnalysis initializeContextAnalysis(ContextDataFlowDiagramUtil contextDFD,
            Context context) {
        var contextProvider = new ContextAwareModelResourceProvider(contextDFD.getModel(), context);

        ContextAwareDataFlowAnalysis contextAnalysis = new ContextAwareDataFlowAnalysisBuilder().standalone()
                .modelProjectName(TestModels.EXAMPLE_MODELS_PROJECT)
                .usePluginActivator(Activator.class)
                .useCustomResourceProvider(contextProvider)
                .build();

        contextAnalysis.initializeAnalysis();
        return contextAnalysis;
    }

    // Loads a data flow diagram and its data dictionary from the DataFlowAnalysis example models
    private static DataFlowDiagramAndDictionary loadModel(String dataFlowDiagram, String dataDictionary) {
        // create own provider
        var provider = new DFDURIResourceProvider(
                ResourceUtils.createRelativePluginURI(dataFlowDiagram, TestModels.EXAMPLE_MODELS_PROJECT),
                ResourceUtils.createRelativePluginURI(dataDictionary, TestModels.EXAMPLE_MODELS_PROJECT));

        // load the model data using the custom provider
        TestModels.buildAnalysis(provider).initializeAnalysis();
        return new DataFlowDiagramAndDictionary(provider.getDataFlowDiagram(), provider.getDataDictionary());
    }

    // Returns the path of a file of the saved transformed model of an example model, e.g. models/OnlineShop/diagram.context
    private static String transformedModelPath(DFDExampleModelResult example, String fileName) {
        return TestModels.TRANSFORMED_MODELS_LOCATION + "/" + example.getModelName() + "/" + fileName;
    }


    // Loads a context DFD with the given provider, by initializing a context-aware analysis
    private static ContextDataFlowDiagramUtil loadContextModel(URIContextAwareResourceProvider provider, String modelProjectName, Class<? extends Plugin> activator) {
        new ContextAwareDataFlowAnalysisBuilder().standalone()
                .modelProjectName(modelProjectName)
                .usePluginActivator(activator)
                .useCustomResourceProvider(provider)
                .build()
                .initializeAnalysis();

        DataFlowDiagramAndDictionary model = new DataFlowDiagramAndDictionary(provider.getDataFlowDiagram(), provider.getDataDictionary());
        return new ContextDataFlowDiagramUtil(model, List.of(provider.getContext()));
    }

    // Builds the normal DFD analysis for the example models project
    private static DFDConfidentialityAnalysis buildAnalysis(DFDResourceProvider provider) {
        return new DFDDataFlowAnalysisBuilder().standalone()
                .modelProjectName(TestModels.EXAMPLE_MODELS_PROJECT)
                .usePluginActivator(Activator.class)
                .useCustomResourceProvider(provider)
                .build();
    }
}
