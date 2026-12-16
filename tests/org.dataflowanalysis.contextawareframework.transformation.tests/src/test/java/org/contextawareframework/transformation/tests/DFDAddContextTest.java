package org.contextawareframework.transformation.tests;

import org.dataflowanalysis.analysis.dsl.AnalysisConstraint;
import org.dataflowanalysis.analysis.dsl.result.DSLResult;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextType;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextValue;
import org.dataflowanalysis.contextawareframework.metamodel.Context.NodeNameContextBindingPredicate;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.contextawareframework.transformation.DFDAddContext;
import org.dataflowanalysis.contextawareframework.transformation.DFDModel;
import org.dataflowanalysis.contextawareframework.transformation.ContextLabelFinder;
import org.dataflowanalysis.contextawareframework.transformation.ContextLabelApplication;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryFactory;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;
import org.dataflowanalysis.dfd.dataflowdiagram.dataflowdiagramFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.IFHospitalViolationResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.OnlineShopResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.contextawareframework.transformation.tests.TransformationAssertions.assertExpectedViolations;
import static org.contextawareframework.transformation.tests.TransformationAssertions.assertLabelsRemoved;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the transformation of DFDs into context DFDs with {@link DFDAddContext}, using the DataFlowAnalysis example
 * models.
 */
public class DFDAddContextTest {

    private DFDAddContext addContext;
    private ContextLabelFinder findContextLabels;


    /**
     * Creates fresh transformation objects for every test.
     */
    @BeforeEach
    public void setUp() {
        this.addContext = new DFDAddContext();
        this.findContextLabels = new ContextLabelFinder();
    }

    /**
     * An empty DFD should give one empty context and keep the given DFD and data dictionary.
     */
    @Test
    public void testTransformEmptyDFD() {
        // dummy objects for dfd
        DataFlowDiagram dfd = dataflowdiagramFactory.eINSTANCE.createDataFlowDiagram();
        DataDictionary dd = datadictionaryFactory.eINSTANCE.createDataDictionary();
        DFDModel model = new DFDModel(dfd, dd);

        List<ContextLabelApplication>  applications = findContextLabels.findContextLabelApplications(model);
        ContextDataFlowDiagramUtil contextDFD = addContext.createContextDataFlowDiagram(model, applications);
        Context firstContext = contextDFD.getContexts().getFirst();

        assertTrue(applications.isEmpty(), "An empty DFD should not contain context label applications");

        assertEquals(1, contextDFD.getContexts().size(), "Exactly one context should be created");
        assertNotNull(firstContext, "Context should not be null");
        assertTrue(firstContext.getContextTypes().isEmpty(), "An empty DFD should not create context types");
        assertTrue(firstContext.getContextDefinitions().isEmpty(), "An empty DFD should not create context definitions");
        assertTrue(firstContext.getContextBindings().isEmpty(), "An empty DFD should not create context bindings");
        assertTrue(firstContext.getContextRequirements().isEmpty(), "An empty DFD should not create context requirements");

        assertSame(model, contextDFD.getModel(), "The given model should be used, not a copy");
    }

    /**
     * Transforms OnlineShop and checks the created Location context. The context-aware analysis of the result must
     * find the expected violation, and only because of the context.
     */
    @Test
    public void testTransformedOnlineShopFindsExpectedViolations() {
        // OnlineShop model from the DataFlowAnalysis example models
        DFDExampleModelResult example = new OnlineShopResult();
        DFDModel model = TestModels.loadExampleModel(example);

        // create contexts in the DFD
        List<ContextLabelApplication> applications = findContextLabels.findContextLabelApplications(model);
        assertEquals(2, applications.size(), "OnlineShop should have two node labels: User -> EU and Database -> nonEU");

        ContextDataFlowDiagramUtil contextDFD = addContext.createContextDataFlowDiagram(model, applications);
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
        DFDModel model = TestModels.loadExampleModel(example);

        // create contexts in the DFD
        List<ContextLabelApplication> applications = findContextLabels.findContextLabelApplications(model);
        assertEquals(14, applications.size(), "Each of the 14 Hospital nodes should have one Zone label");

        ContextDataFlowDiagramUtil contextDFD = addContext.createContextDataFlowDiagram(model, applications);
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
        Set<String> trustedNodes = model.dfd().getNodes().stream()
                .map(Node::getEntityName)
                .filter(name -> !name.equals("Attacker"))
                .collect(Collectors.toSet());
        assertEquals(Map.of("Trust", trustedNodes, "Attack", Set.of("Attacker")), nodeNamesByValue(zone));

        assertLabelsRemoved(contextDFD);

        // data labeled Level = High must never reach a node with Zone = Attack
        assertContextCausesExpectedViolations(example, contextDFD, firstContext);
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
                                                              ContextDataFlowDiagramUtil contextDFD, Context context) {
        AnalysisConstraint constraint = example.getDSLConstraints().getFirst();

        // analyze the transformed DFD which should find the expected violations with the constraint
        List<DSLResult> violations = constraint.findViolations(TestModels.analyzeWithContext(contextDFD, context));
        assertFalse(violations.isEmpty());
        assertExpectedViolations(example, violations);

        // without the context the nodes have no labels, so the violations must disappear
        Context emptyContext = ContextFactory.eINSTANCE.createContext();
        List<DSLResult> violationsWithoutContext =
                constraint.findViolations(TestModels.analyzeWithContext(contextDFD, emptyContext));
        assertTrue(violationsWithoutContext.isEmpty(), "The violations should come from the context");
    }
}
