package org.contextawareframework.transformation.tests;

import org.dataflowanalysis.analysis.core.AbstractVertex;
import org.dataflowanalysis.analysis.core.FlowGraphCollection;
import org.dataflowanalysis.analysis.dfd.DFDConfidentialityAnalysis;
import org.dataflowanalysis.analysis.dfd.DFDDataFlowAnalysisBuilder;
import org.dataflowanalysis.analysis.dfd.core.DFDVertex;
import org.dataflowanalysis.analysis.dfd.resource.DFDModelResourceProvider;
import org.dataflowanalysis.analysis.dfd.resource.DFDResourceProvider;
import org.dataflowanalysis.analysis.dfd.resource.DFDURIResourceProvider;
import org.dataflowanalysis.analysis.dsl.AnalysisConstraint;
import org.dataflowanalysis.analysis.dsl.result.DSLResult;
import org.dataflowanalysis.analysis.utils.ResourceUtils;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysis;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysisBuilder;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextType;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextValue;
import org.dataflowanalysis.contextawareframework.metamodel.Context.NodeNameContextBindingPredicate;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagram;
import org.dataflowanalysis.contextawareframework.transformation.DFDAddContext;
import org.dataflowanalysis.contextawareframework.transformation.DFDModel;
import org.dataflowanalysis.contextawareframework.transformation.DFDRemoveContext;
import org.dataflowanalysis.contextawareframework.transformation.ContextLabelFinder;
import org.dataflowanalysis.contextawareframework.transformation.NodeContextLabelApplication;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryFactory;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;
import org.dataflowanalysis.dfd.dataflowdiagram.dataflowdiagramFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.examplemodels.Activator;
import org.dataflowanalysis.examplemodels.TuhhModels;
import org.dataflowanalysis.examplemodels.results.ExpectedViolation;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.IFHospitalViolationResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.OnlineShopResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the transformation of DFDs into context DFDs and back, using the DataFlowAnalysis example models.
 */
public class DFDAddContextTest {

    // all models are loaded from the DataFlowAnalysis example models project
    private static final String EXAMPLE_MODELS_PROJECT = "org.dataflowanalysis.examplemodels";
    private static final String TUHH_LOCATION = "scenarios/dfd/TUHH-Models";

    private DFDAddContext addContext;
    private DFDRemoveContext removeContext;
    private ContextLabelFinder findContextLabels;


    /**
     * Creates fresh transformation objects for every test.
     */
    @BeforeEach
    public void setUp() {
        this.addContext = new DFDAddContext();
        this.removeContext = new DFDRemoveContext();
        this.findContextLabels = new ContextLabelFinder();
    }

    /**
     * An empty DFD should give one empty context and keep the given DFD and data dictionary.
     */
    @Test
    public void testConvertEmptyDFD() {
        // dummy objects for dfd
        DataFlowDiagram dfd = dataflowdiagramFactory.eINSTANCE.createDataFlowDiagram();
        DataDictionary dd = datadictionaryFactory.eINSTANCE.createDataDictionary();

        List<NodeContextLabelApplication>  applications = findContextLabels.findContextLabelApplications(dfd, dd);
        ContextDataFlowDiagram contextDFD = addContext.createContextDataFlowDiagram(dfd, dd, applications);
        Context firstContext = contextDFD.getContexts().getFirst();

        assertTrue(applications.isEmpty(), "An empty DFD should not contain context label applications");

        assertEquals(1, contextDFD.getContexts().size(), "Exactly one context should be created");
        assertNotNull(firstContext, "Context should not be null");
        assertTrue(firstContext.getContextTypes().isEmpty(), "An empty DFD should not create context types");
        assertTrue(firstContext.getContextDefinitions().isEmpty(), "An empty DFD should not create context definitions");
        assertTrue(firstContext.getContextBindings().isEmpty(), "An empty DFD should not create context bindings");
        assertTrue(firstContext.getContextRequirements().isEmpty(), "An empty DFD should not create context requirements");

        assertSame(dfd, contextDFD.getDfd(), "The given DFD should be used, not a copy");
        assertSame(dd, contextDFD.getDd(), "The given data dictionary should be used, not a copy");
    }

    /**
     * Transforms OnlineShop and checks the created Location context. The context-aware analysis of the result must
     * find the expected violation, and only because of the context.
     */
    @Test
    public void testTransformedOnlineShopFindsExpectedViolations() {
        // OnlineShop model from the DataFlowAnalysis example models
        DFDExampleModelResult example = new OnlineShopResult();
        DFDModel model = loadExampleModel(example);

        // get the DataFlowDiagram and the DataDictionary
        DataFlowDiagram dfd = model.dfd();
        DataDictionary dd = model.dd();

        // create contexts in the DFD
        List<NodeContextLabelApplication> applications = findContextLabels.findContextLabelApplications(dfd, dd);
        assertEquals(2, applications.size(), "OnlineShop should have two node labels: User -> EU and Database -> nonEU");

        ContextDataFlowDiagram contextDFD = addContext.createContextDataFlowDiagram(dfd, dd, applications);
        assertEquals(1, contextDFD.getContexts().size(), "Exactly one context should be created");
        Context firstContext = contextDFD.getContexts().getFirst();

        // check context
        assertNotNull(firstContext, "Context should not be null");
        assertEquals(1, firstContext.getContextTypes().size());
        ContextType location = firstContext.getContextTypes().getFirst();
        assertEquals("Location", location.getName());
        assertEquals(2, firstContext.getContextDefinitions().size());
        assertEquals(2, firstContext.getContextBindings().size());
        assertTrue(firstContext.getContextRequirements().isEmpty());

        // each context value must be bound to the node that had the label, independent of the order
        assertEquals(Map.of("EU", Set.of("User"), "nonEU", Set.of("Database")), nodeNamesByValue(location));

        assertLabelsRemoved(contextDFD);

        // data labeled Sensitivity = Personal must never reach a node with Location = nonEU
        assertContextCausesExpectedViolations(example, contextDFD, firstContext);
    }

    /**
     * Transforms IF-Hospital and checks the created Zone context, where many nodes share one value. The context-aware
     * analysis of the result must find the expected violation, and only because of the context.
     */
    @Test
    public void testTransformedHospitalFindsExpectedViolations() {
        // Hospital model from the DataFlowAnalysis example models
        DFDExampleModelResult example = new IFHospitalViolationResult();
        DFDModel model = loadExampleModel(example);

        // get the DataFlowDiagram and the DataDictionary
        DataFlowDiagram dfd = model.dfd();
        DataDictionary dd = model.dd();

        // create contexts in the DFD
        List<NodeContextLabelApplication> applications = findContextLabels.findContextLabelApplications(dfd, dd);
        assertEquals(14, applications.size(), "Each of the 14 Hospital nodes should have one Zone label");

        ContextDataFlowDiagram contextDFD = addContext.createContextDataFlowDiagram(dfd, dd, applications);
        assertEquals(1, contextDFD.getContexts().size(), "Exactly one context should be created");
        Context firstContext = contextDFD.getContexts().getFirst();

        // check context
        assertEquals(1, firstContext.getContextTypes().size());
        ContextType zone = firstContext.getContextTypes().getFirst();
        assertEquals("Zone", zone.getName());
        assertEquals(14, firstContext.getContextDefinitions().size(), "Each node should get its own context application");
        assertEquals(2, firstContext.getContextBindings().size(), "Nodes with the same label should share one binding");
        assertTrue(firstContext.getContextRequirements().isEmpty());

        // only the Attacker is in the attack zone, all other nodes are trusted
        Set<String> trustedNodes = dfd.getNodes().stream()
                .map(Node::getEntityName)
                .filter(name -> !name.equals("Attacker"))
                .collect(Collectors.toSet());
        assertEquals(Map.of("Trust", trustedNodes, "Attack", Set.of("Attacker")), nodeNamesByValue(zone));

        assertLabelsRemoved(contextDFD);

        // data labeled Level = High must never reach a node with Zone = Attack
        assertContextCausesExpectedViolations(example, contextDFD, firstContext);
    }

    /**
     * Transforms an example model into a context DFD and back. The restored DFD must have its original labels and
     * the normal analysis must still find the expected violations.
     *
     * @param example the example model
     */
    @ParameterizedTest
    @MethodSource("examplesWithExpectedViolations")
    public void testRoundTripKeepsExpectedViolations(DFDExampleModelResult example) {
        DFDModel restored = assertRoundTripRestoresLabels(loadExampleModel(example));

        // the restored DFD must give the same violations as the original one
        AnalysisConstraint constraint = example.getDSLConstraints().getFirst();
        assertExpectedViolations(example, constraint.findViolations(analyze(restored)));
    }

    /**
     * Transforms a TUHH model into a context DFD and back. The restored DFD must have exactly its original labels.
     *
     * @param modelName the TUHH variant, e.g. {@code sqshq_18}
     */
    @ParameterizedTest
    @MethodSource("tuhhModels")
    public void testTuhhRoundTripRestoresLabels(String modelName) {
        assertRoundTripRestoresLabels(loadTuhhModel(modelName));
    }

    /**
     * Transforms a TUHH model into a context DFD. The context-aware analysis must give every node the same vertex
     * characteristics as the normal analysis of the original model.
     *
     * @param modelName the TUHH variant, e.g. {@code sqshq_18}
     */
    @Disabled("Needs a fix in ContextAwareVertex: only the sink of a flow graph gets its context characteristics")
    @ParameterizedTest
    @MethodSource("tuhhModels")
    public void testTuhhContextAnalysisKeepsVertexCharacteristics(String modelName) {
        assertContextAnalysisKeepsVertexCharacteristics(loadTuhhModel(modelName));
    }

    /**
     * Example models with a constraint and expected violations, used by the round-trip test.
     *
     * @return the example models
     */
    private static Stream<DFDExampleModelResult> examplesWithExpectedViolations() {
        return Stream.of(new OnlineShopResult(), new IFHospitalViolationResult());
    }

    /**
     * All variants of the TUHH microservice models, named like {@code sqshq_18}.
     *
     * @return the variant names, sorted
     */
    private static Stream<String> tuhhModels() {
        return TuhhModels.getTuhhModels().entrySet().stream()
                .flatMap(entry -> entry.getValue().stream().map(variant -> entry.getKey() + "_" + variant))
                .sorted();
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
        ContextDataFlowDiagram contextDFD = transform(model);
        assertLabelsRemoved(contextDFD);

        // transform back into a DFD with labels
        DFDModel restored = removeContext.createDataFlowDiagram(contextDFD);
        assertSame(model.dfd(), restored.dfd(), "The given DFD should be restored, not a copy");
        assertSame(model.dd(), restored.dd(), "The data dictionary should stay the same");

        // every node must have exactly its original labels again
        assertEquals(originalLabels, labelIdsByNodeId(restored.dfd()));
        return restored;
    }

    /**
     * Transforms a model into a context DFD and checks that the context-aware analysis of the context DFD sees the
     * same vertex characteristics as the analysis of the original model.
     *
     * @param model the model to transform; it is modified in place
     */
    private void assertContextAnalysisKeepsVertexCharacteristics(DFDModel model) {
        // analyze the original model first, because the transformation removes the labels in place
        Map<String, Set<String>> originalCharacteristics = vertexCharacteristicsByNodeId(analyze(model));

        // transform into a context DFD
        ContextDataFlowDiagram contextDFD = transform(model);
        assertLabelsRemoved(contextDFD);

        // the context-aware analysis must see the same vertex characteristics as the original analysis
        FlowGraphCollection contextFlowGraphs = analyzeWithContext(contextDFD, contextDFD.getContexts().getFirst());
        assertEquals(originalCharacteristics, vertexCharacteristicsByNodeId(contextFlowGraphs));
    }

    /**
     * Transforms a model into a context DFD, moving all node labels into one context.
     *
     * @param model the model to transform; it is modified in place
     * @return the context DFD
     */
    private ContextDataFlowDiagram transform(DFDModel model) {
        List<NodeContextLabelApplication> applications =
                findContextLabels.findContextLabelApplications(model.dfd(), model.dd());
        return addContext.createContextDataFlowDiagram(model.dfd(), model.dd(), applications);
    }

    /**
     * Checks that the transformation moved all node labels into the context.
     *
     * @param contextDFD the transformed DFD
     */
    private static void assertLabelsRemoved(ContextDataFlowDiagram contextDFD) {
        assertTrue(contextDFD.getDfd().getNodes().stream().allMatch(node -> node.getProperties().isEmpty()),
                "All node labels should have been moved into the context");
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

    /**
     * Collects for each value of a context type the names of the nodes bound to it.
     *
     * @param contextType the context type whose values are collected
     * @return the node names per context value name
     */
    private static Map<String, Set<String>> nodeNamesByValue(ContextType contextType) {
        return contextType.getContextValue().stream()
                .collect(Collectors.toMap(ContextValue::getName, value -> value.getContextBinding()
                        .getContextBindingPredicates().stream()
                        .map(predicate -> ((NodeNameContextBindingPredicate) predicate).getName())
                        .collect(Collectors.toSet())));
    }

    /**
     * Checks that the analysis of the transformed DFD finds exactly the expected violations of the example model,
     * and that these violations disappear when the analysis runs with an empty context.
     *
     * @param example    the example model that defines the constraint and the expected violations
     * @param contextDFD the transformed DFD
     * @param context    the context created by the transformation
     */
    private static void assertContextCausesExpectedViolations(DFDExampleModelResult example,
                                                              ContextDataFlowDiagram contextDFD, Context context) {
        AnalysisConstraint constraint = example.getDSLConstraints().getFirst();

        // analyze the transformed DFD which should find the expected violations with the constraint
        List<DSLResult> violations = constraint.findViolations(analyzeWithContext(contextDFD, context));
        assertFalse(violations.isEmpty());
        assertExpectedViolations(example, violations);

        // without the context the nodes have no labels, so the violations must disappear
        Context emptyContext = ContextFactory.eINSTANCE.createContext();
        List<DSLResult> violationsWithoutContext = constraint.findViolations(analyzeWithContext(contextDFD, emptyContext));
        assertTrue(violationsWithoutContext.isEmpty(), "The violations should come from the context");
    }

    /**
     * Checks that the found violations are exactly the expected violations of the example model.
     * Violations are compared by the ID of the violating node, not by the flow graph index,
     * because the context-aware analysis may order its flow graphs differently.
     *
     * @param example    the example model that defines the expected violations
     * @param violations the violations found by the analysis
     */
    private static void assertExpectedViolations(DFDExampleModelResult example, List<DSLResult> violations) {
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

    /**
     * Loads the data flow diagram and data dictionary of an example model.
     *
     * @param example the example model to load
     * @return the loaded model
     */
    private static DFDModel loadExampleModel(DFDExampleModelResult example) {
        return loadModel(example.getDataFlowDiagram(), example.getDataDictionary());
    }

    /**
     * Loads a variant of the TUHH microservice models.
     *
     * @param modelName the name of the variant, e.g. {@code sqshq_18}
     * @return the loaded model
     */
    private static DFDModel loadTuhhModel(String modelName) {
        // e.g. sqshq_18 lies in TUHH-Models/sqshq/
        String repository = modelName.substring(0, modelName.lastIndexOf('_'));
        String path = TUHH_LOCATION + "/" + repository + "/" + modelName;
        return loadModel(path + ".dataflowdiagram", path + ".datadictionary");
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
     * Runs the normal DFD analysis on a DFD with labels.
     *
     * @param model the DFD and data dictionary to analyze
     * @return the evaluated flow graphs
     */
    private static FlowGraphCollection analyze(DFDModel model) {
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
    private static FlowGraphCollection analyzeWithContext(ContextDataFlowDiagram contextDFD, Context context) {
        var contextProvider = new ContextAwareModelResourceProvider(contextDFD.getDfd(), contextDFD.getDd(), context);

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
