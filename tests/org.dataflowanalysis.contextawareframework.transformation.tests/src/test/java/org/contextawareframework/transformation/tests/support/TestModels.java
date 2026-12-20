package org.contextawareframework.transformation.tests.support;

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
import org.dataflowanalysis.contextawareframework.transformation.DFDAddContext;
import org.dataflowanalysis.contextawareframework.transformation.DFDSaveContext;
import org.dataflowanalysis.contextawareframework.transformation.label.ContextLabelApplication;
import org.dataflowanalysis.contextawareframework.transformation.label.ContextLabelFinder;
import org.dataflowanalysis.contextawareframework.transformation.variant.ContextVariantGenerator;
import org.dataflowanalysis.contextawareframework.transformation.variant.DFDVariantMerger;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.examplemodels.Activator;
import org.dataflowanalysis.examplemodels.TuhhModels;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.IFHospitalViolationResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.OnlineShopResult;
import org.eclipse.core.runtime.Plugin;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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
    private static final String TUHH_CATALOGUE_LOCATION = TestModels.TRANSFORMED_MODELS_LOCATION + "/TUHH-Models";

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
     * Groups of TUHH variants of the same repository with the same structure, which {@link DFDVariantMerger} can merge
     * into one context DFD. Only groups with at least two variants are returned.
     *
     * @return the variant names of each group in the order of their numbers, e.g.
     *         {@code [jferrater_0, jferrater_2, jferrater_7, jferrater_8]}
     */
    public static Stream<List<String>> tuhhVariantGroups() {
        DFDVariantMerger merger = new DFDVariantMerger();
        Map<List<Object>, List<String>> groups = new LinkedHashMap<>();
        TuhhModels.getTuhhModels().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> entry.getValue().stream().sorted().forEach(variant -> {
                    String modelName = entry.getKey() + "_" + variant;
                    DFDVariantMerger.Structure structure = merger.structureOf(TestModels.loadTuhhModel(modelName).dataFlowDiagram());
                    groups.computeIfAbsent(List.of(entry.getKey(), structure), key -> new ArrayList<>()).add(modelName);
                }));
        return groups.values().stream().filter(group -> group.size() > 1);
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
        String repository = TestModels.repositoryOf(modelName);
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
     * Loads TUHH variants and merges them into one context DFD with {@link DFDVariantMerger}.
     *
     * @param variantNames the variants with the same structure, e.g. {@code [jferrater_0, jferrater_2]}
     * @return the model of the first variant with one context per variant
     */
    public static ContextDataFlowDiagramUtil mergeTuhhVariants(List<String> variantNames) {
        return new DFDVariantMerger().merge(variantNames.stream().map(TestModels::loadTuhhModel).toList());
    }

    /**
     * Saves merged TUHH variants like the catalogue models in the transformation test models project: the data flow
     * diagram and data dictionary as {@code diagram.*}, and the context of each variant named after the variant, e.g.
     * {@code jferrater_2.context}.
     *
     * @param merged       the merged variants
     * @param variantNames the names of the variants in the order of their contexts
     * @param folder       the folder to save into
     * @throws IOException if a file cannot be written
     */
    public static void saveTuhhVariants(ContextDataFlowDiagramUtil merged, List<String> variantNames, Path folder)
            throws IOException {
        new DFDSaveContext().save(merged, URI.createFileURI(folder.toAbsolutePath().normalize().toString()),
                DFDSaveContext.DEFAULT_NAME, variantNames);
    }

    /**
     * Returns the folder of merged TUHH variants in the transformation test models project, e.g.
     * {@code models/TUHH-Models/jferrater/jferrater_0_2_7_8}.
     *
     * @param variantNames the merged variants
     * @return the folder, relative to the resources of the test models project
     */
    public static String tuhhCatalogueFolder(List<String> variantNames) {
        String repository = TestModels.repositoryOf(variantNames.getFirst());
        String variants = variantNames.stream()
                .map(name -> name.substring(name.lastIndexOf('_') + 1))
                .collect(Collectors.joining("_"));
        return TestModels.TUHH_CATALOGUE_LOCATION + "/" + repository + "/" + repository + "_" + variants;
    }

    /**
     * Loads merged TUHH variants from the transformation test models project, with the context of one variant.
     *
     * @param variantNames the merged variants
     * @param variantName  the variant whose context is loaded
     * @return the loaded model with the context of the variant
     */
    public static ContextDataFlowDiagramUtil loadTuhhCatalogueModel(List<String> variantNames, String variantName) {
        String folder = TestModels.tuhhCatalogueFolder(variantNames);
        return TestModels.loadContextModel(new URIContextAwareResourceProvider(
                ResourceUtils.createRelativePluginURI(folder + "/" + DFDSaveContext.DATA_FLOW_DIAGRAM_FILE, TestModels.TRANSFORMED_MODELS_PROJECT),
                ResourceUtils.createRelativePluginURI(folder + "/" + DFDSaveContext.DATA_DICTIONARY_FILE, TestModels.TRANSFORMED_MODELS_PROJECT),
                ResourceUtils.createRelativePluginURI(folder + "/" + variantName + ".context", TestModels.TRANSFORMED_MODELS_PROJECT)),
                TestModels.TRANSFORMED_MODELS_PROJECT, TestModels.TRANSFORMED_MODELS_ACTIVATOR);
    }

    /**
     * Reads the file of a loaded resource, also when it lies inside a jar.
     *
     * @param resource the loaded resource
     * @return the content of its file
     * @throws IOException if the file cannot be read
     */
    public static String readFile(Resource resource) throws IOException {
        // the resource set knows where files of the test models project are, also inside a jar
        try (InputStream input = resource.getResourceSet().getURIConverter().createInputStream(resource.getURI())) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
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
        return TestModels.loadSavedModel(folder, DFDSaveContext.CONTEXT_FILE);
    }

    /**
     * Loads a context DFD that was saved into a folder, with one of its contexts.
     *
     * @param folder      the folder with the saved files
     * @param contextFile the file name of the context, e.g. {@code diagram-1.context}
     * @return the loaded model with the context
     */
    public static ContextDataFlowDiagramUtil loadSavedModel(Path folder, String contextFile) {
        URI folderUri = URI.createFileURI(folder.toAbsolutePath().normalize().toString());
        return TestModels.loadContextModel(new URIContextAwareResourceProvider(
                folderUri.appendSegment(DFDSaveContext.DATA_FLOW_DIAGRAM_FILE),
                folderUri.appendSegment(DFDSaveContext.DATA_DICTIONARY_FILE),
                folderUri.appendSegment(contextFile)), TestModels.EXAMPLE_MODELS_PROJECT, Activator.class);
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

    // Returns the repository of a TUHH variant, e.g. sqshq for sqshq_18
    private static String repositoryOf(String modelName) {
        return modelName.substring(0, modelName.lastIndexOf('_'));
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
