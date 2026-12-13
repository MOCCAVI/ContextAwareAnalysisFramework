package org.contextawareframework.transformation.tests;

import org.dataflowanalysis.analysis.core.AbstractVertex;
import org.dataflowanalysis.analysis.dfd.DFDConfidentialityAnalysis;
import org.dataflowanalysis.analysis.dfd.DFDDataFlowAnalysisBuilder;
import org.dataflowanalysis.analysis.dfd.core.DFDFlowGraphCollection;
import org.dataflowanalysis.analysis.dfd.resource.DFDModelResourceProvider;
import org.dataflowanalysis.analysis.dfd.resource.DFDURIResourceProvider;
import org.dataflowanalysis.analysis.dsl.AnalysisConstraint;
import org.dataflowanalysis.analysis.dsl.result.DSLResult;
import org.dataflowanalysis.analysis.utils.ResourceUtils;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysis;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysisBuilder;
import org.dataflowanalysis.contextawareframework.analysis.core.ContextAwareFlowGraphCollection;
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
import org.dataflowanalysis.examplemodels.results.ExpectedViolation;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.IFHospitalViolationResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.OnlineShopResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

public class DFDAddContextTest {

    private DFDAddContext addContext;
    private DFDRemoveContext removeContext;
    private ContextLabelFinder findContextLabels;


    @BeforeEach
    public void setUp() {
        this.addContext = new DFDAddContext();
        this.removeContext = new DFDRemoveContext();
        this.findContextLabels = new ContextLabelFinder();
    }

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

    @Test
    public void testTransformedOnlineShopFindsExpectedViolations() {
        // OnlineShop model from the DataFlowAnalysis example models
        DFDExampleModelResult example = new OnlineShopResult();
        DFDURIResourceProvider provider = loadExampleModel(example);

        // get the DataFlowDiagram and the DataDictionary
        DataFlowDiagram dfd = provider.getDataFlowDiagram();
        DataDictionary dd = provider.getDataDictionary();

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

    @Test
    public void testTransformedHospitalFindsExpectedViolations() {
        // Hospital model from the DataFlowAnalysis example models
        DFDExampleModelResult example = new IFHospitalViolationResult();
        DFDURIResourceProvider provider = loadExampleModel(example);

        // get the DataFlowDiagram and the DataDictionary
        DataFlowDiagram dfd = provider.getDataFlowDiagram();
        DataDictionary dd = provider.getDataDictionary();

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

    @Test
    public void testOnlineShopRoundTripRestoresLabels() {
        assertRoundTripRestoresLabels(new OnlineShopResult());
    }

    @Test
    public void testHospitalRoundTripRestoresLabels() {
        assertRoundTripRestoresLabels(new IFHospitalViolationResult());
    }

    /**
     * Transforms an example model into a context DFD and back. Checks that every node has exactly its original labels
     * again and that the analysis of the restored DFD still finds the expected violations.
     *
     * @param example the example model to transform
     */
    private void assertRoundTripRestoresLabels(DFDExampleModelResult example) {
        DFDURIResourceProvider provider = loadExampleModel(example);
        DataFlowDiagram dfd = provider.getDataFlowDiagram();
        DataDictionary dd = provider.getDataDictionary();

        // remember the original labels, because the transformation removes them in place
        Map<String, Set<String>> originalLabels = labelIdsByNodeId(dfd);

        // transform into a context DFD
        List<NodeContextLabelApplication> applications = findContextLabels.findContextLabelApplications(dfd, dd);
        ContextDataFlowDiagram contextDFD = addContext.createContextDataFlowDiagram(dfd, dd, applications);
        assertLabelsRemoved(contextDFD);

        // transform back into a DFD with labels
        DFDModel restored = removeContext.createDataFlowDiagram(contextDFD);
        assertSame(dfd, restored.dfd(), "The given DFD should be restored, not a copy");
        assertSame(dd, restored.dd(), "The data dictionary should stay the same");

        // every node must have exactly its original labels again
        assertEquals(originalLabels, labelIdsByNodeId(restored.dfd()));

        // the restored DFD must give the same violations as the original one
        List<DSLResult> violations = analyze(example, restored);
        assertExpectedViolations(example, violations);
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
        List<DSLResult> violations = analyzeWithContext(example, contextDFD, context, constraint);
        assertFalse(violations.isEmpty());
        assertExpectedViolations(example, violations);

        // without the context the nodes have no labels, so the violations must disappear
        Context emptyContext = ContextFactory.eINSTANCE.createContext();
        List<DSLResult> violationsWithoutContext = analyzeWithContext(example, contextDFD, emptyContext, constraint);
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
     * @return the provider containing the loaded models
     */
    private static DFDURIResourceProvider loadExampleModel(DFDExampleModelResult example) {
        // create own provider
        var provider = new DFDURIResourceProvider(
                ResourceUtils.createRelativePluginURI(example.getDataFlowDiagram(), example.getModelProjectName()),
                ResourceUtils.createRelativePluginURI(example.getDataDictionary(), example.getModelProjectName()));

        // load the model data using the custom provider
        DFDConfidentialityAnalysis analysis = new DFDDataFlowAnalysisBuilder().standalone()
                .modelProjectName(example.getModelProjectName())
                .usePluginActivator(example.getPluginActivator())
                .useCustomResourceProvider(provider)
                .build();

        analysis.initializeAnalysis();
        return provider;
    }

    /**
     * Runs the context-aware analysis on a transformed DFD with the given context.
     *
     * @param example    the example model the DFD was loaded from
     * @param contextDFD the transformed DFD
     * @param context    the context to analyze with
     * @param constraint the constraint to check
     * @return the violations of the constraint
     */
    private static List<DSLResult> analyzeWithContext(DFDExampleModelResult example, ContextDataFlowDiagram contextDFD,
                                                      Context context, AnalysisConstraint constraint) {
        var contextProvider = new ContextAwareModelResourceProvider(contextDFD.getDfd(), contextDFD.getDd(), context);

        ContextAwareDataFlowAnalysis contextAnalysis = new ContextAwareDataFlowAnalysisBuilder().standalone()
                .modelProjectName(example.getModelProjectName())
                .usePluginActivator(example.getPluginActivator())
                .useCustomResourceProvider(contextProvider)
                .build();

        contextAnalysis.initializeAnalysis();

        ContextAwareFlowGraphCollection flowGraphs = contextAnalysis.findFlowGraphs();
        flowGraphs.evaluate();
        return constraint.findViolations(flowGraphs);
    }

    /**
     * Runs the normal DFD analysis on a DFD with labels and checks the first constraint of the example model.
     *
     * @param example the example model the DFD was loaded from
     * @param model   the DFD and data dictionary to analyze
     * @return the violations of the constraint
     */
    private static List<DSLResult> analyze(DFDExampleModelResult example, DFDModel model) {
        var provider = new DFDModelResourceProvider(model.dd(), model.dfd());

        DFDConfidentialityAnalysis analysis = new DFDDataFlowAnalysisBuilder().standalone()
                .modelProjectName(example.getModelProjectName())
                .usePluginActivator(example.getPluginActivator())
                .useCustomResourceProvider(provider)
                .build();

        analysis.initializeAnalysis();

        DFDFlowGraphCollection flowGraphs = analysis.findFlowGraphs();
        flowGraphs.evaluate();
        return example.getDSLConstraints().getFirst().findViolations(flowGraphs);
    }
}
