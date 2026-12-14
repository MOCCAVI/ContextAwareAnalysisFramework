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
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagram;
import org.dataflowanalysis.contextawareframework.transformation.ContextLabelFinder;
import org.dataflowanalysis.contextawareframework.transformation.DFDAddContext;
import org.dataflowanalysis.contextawareframework.transformation.DFDModel;
import org.dataflowanalysis.contextawareframework.transformation.NodeContextLabelApplication;
import org.dataflowanalysis.examplemodels.Activator;
import org.dataflowanalysis.examplemodels.TuhhModels;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.IFHospitalViolationResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.OnlineShopResult;

import java.util.List;
import java.util.stream.Stream;

/**
 * Loads, transforms and analyzes the DataFlowAnalysis example models for the transformation tests.
 */
public final class TestModels {

    // all models are loaded from the DataFlowAnalysis example models project
    private static final String EXAMPLE_MODELS_PROJECT = "org.dataflowanalysis.examplemodels";
    private static final String TUHH_LOCATION = "scenarios/dfd/TUHH-Models";

    /**
     * Only static helpers, no instances.
     */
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
    public static DFDModel loadExampleModel(DFDExampleModelResult example) {
        return loadModel(example.getDataFlowDiagram(), example.getDataDictionary());
    }

    /**
     * Loads a variant of the TUHH microservice models.
     *
     * @param modelName the name of the variant, e.g. {@code sqshq_18}
     * @return the loaded model
     */
    public static DFDModel loadTuhhModel(String modelName) {
        // e.g. sqshq_18 lies in TUHH-Models/sqshq/
        String repository = modelName.substring(0, modelName.lastIndexOf('_'));
        String path = TUHH_LOCATION + "/" + repository + "/" + modelName;
        return loadModel(path + ".dataflowdiagram", path + ".datadictionary");
    }

    /**
     * Transforms a model into a context DFD, moving all node labels into one context.
     *
     * @param model the model to transform; it is modified in place
     * @return the context DFD
     */
    public static ContextDataFlowDiagram transform(DFDModel model) {
        List<NodeContextLabelApplication> applications = new ContextLabelFinder().findContextLabelApplications(model);
        return new DFDAddContext().createContextDataFlowDiagram(model, applications);
    }

    /**
     * Runs the normal DFD analysis on a DFD with labels.
     *
     * @param model the DFD and data dictionary to analyze
     * @return the evaluated flow graphs
     */
    public static FlowGraphCollection analyze(DFDModel model) {
        DFDConfidentialityAnalysis analysis = buildAnalysis(new DFDModelResourceProvider(model.dd(), model.dfd()));
        analysis.initializeAnalysis();

        FlowGraphCollection flowGraphs = analysis.findFlowGraphs();
        flowGraphs.evaluate();
        return flowGraphs;
    }

    /**
     * Runs the context-aware analysis on a transformed DFD with the given context.
     *
     * @param contextDFD the transformed DFD
     * @param context    the context to analyze with
     * @return the evaluated flow graphs
     */
    public static FlowGraphCollection analyzeWithContext(ContextDataFlowDiagram contextDFD, Context context) {
        var contextProvider = new ContextAwareModelResourceProvider(contextDFD.getModel(), context);

        ContextAwareDataFlowAnalysis contextAnalysis = new ContextAwareDataFlowAnalysisBuilder().standalone()
                .modelProjectName(EXAMPLE_MODELS_PROJECT)
                .usePluginActivator(Activator.class)
                .useCustomResourceProvider(contextProvider)
                .build();

        contextAnalysis.initializeAnalysis();

        FlowGraphCollection flowGraphs = contextAnalysis.findFlowGraphs();
        flowGraphs.evaluate();
        return flowGraphs;
    }

    /**
     * Loads a data flow diagram and its data dictionary from the DataFlowAnalysis example models.
     *
     * @param dataFlowDiagram the path of the data flow diagram inside the example models project
     * @param dataDictionary  the path of the data dictionary inside the example models project
     * @return the loaded model
     */
    private static DFDModel loadModel(String dataFlowDiagram, String dataDictionary) {
        // create own provider
        var provider = new DFDURIResourceProvider(
                ResourceUtils.createRelativePluginURI(dataFlowDiagram, EXAMPLE_MODELS_PROJECT),
                ResourceUtils.createRelativePluginURI(dataDictionary, EXAMPLE_MODELS_PROJECT));

        // load the model data using the custom provider
        buildAnalysis(provider).initializeAnalysis();
        return new DFDModel(provider.getDataFlowDiagram(), provider.getDataDictionary());
    }

    /**
     * Builds the normal DFD analysis for the example models project.
     *
     * @param provider the provider of the DFD and data dictionary
     * @return the analysis, not yet initialized
     */
    private static DFDConfidentialityAnalysis buildAnalysis(DFDResourceProvider provider) {
        return new DFDDataFlowAnalysisBuilder().standalone()
                .modelProjectName(EXAMPLE_MODELS_PROJECT)
                .usePluginActivator(Activator.class)
                .useCustomResourceProvider(provider)
                .build();
    }
}
