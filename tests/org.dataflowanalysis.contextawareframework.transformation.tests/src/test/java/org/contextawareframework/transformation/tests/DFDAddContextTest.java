package org.contextawareframework.transformation.tests;

import org.contextawareframework.transformation.tests.support.TestModels;
import org.contextawareframework.transformation.tests.support.TransformationAssertions;
import org.dataflowanalysis.analysis.dsl.AnalysisConstraint;
import org.dataflowanalysis.analysis.dsl.result.DSLResult;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextType;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextValue;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDDataContextApplication;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDNodeContextApplication;
import org.dataflowanalysis.contextawareframework.metamodel.Context.NodeNameContextBindingPredicate;
import org.dataflowanalysis.contextawareframework.transformation.label.AssignmentLabels;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.contextawareframework.transformation.DFDAddContext;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryFactory;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;
import org.dataflowanalysis.dfd.dataflowdiagram.dataflowdiagramFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.IFHospitalViolationResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.OnlineShopResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the transformation of DFDs into context DFDs with {@link DFDAddContext},
 * using the DataFlowAnalysis example models.
 */
public class DFDAddContextTest {

    /**
     * An empty DFD should give one empty context and keep the given DFD and data dictionary.
     */
    @Test
    public void testTransformEmptyDFD() {
        // dummy objects for dfd
        DataFlowDiagram dfd = dataflowdiagramFactory.eINSTANCE.createDataFlowDiagram();
        DataDictionary dd = datadictionaryFactory.eINSTANCE.createDataDictionary();
        DataFlowDiagramAndDictionary model = new DataFlowDiagramAndDictionary(dfd, dd);

        ContextDataFlowDiagramUtil contextDFD = TestModels.transform(model);
        Context firstContext = contextDFD.getContexts().getFirst();

        assertEquals(1, contextDFD.getContexts().size(), "Exactly one context should be created");
        assertNotNull(firstContext, "Context should not be null");
        assertTrue(firstContext.getContextTypes().isEmpty(), "An empty DFD should not create context types");
        assertTrue(firstContext.getContextDefinitions().isEmpty(), "An empty DFD should not create context definitions");
        assertTrue(firstContext.getContextBindings().isEmpty(), "An empty DFD should not create context bindings");
        assertTrue(firstContext.getContextRequirements().isEmpty(), "An empty DFD should not create context requirements");

        assertSame(model, contextDFD.getModel(), "The given model should be used, not a copy");
    }

    /**
     * Transforms OnlineShop and checks the created Location context. The context-aware analysis of
     * the result must find the expected violation, and only because of the context.
     */
    @Test
    public void testTransformedOnlineShopFindsExpectedViolations() {
        // load OnlineShop model from the DataFlowAnalysis example models
        DFDExampleModelResult example = new OnlineShopResult();
        DataFlowDiagramAndDictionary model = TestModels.loadExampleModel(example);

        // create contexts in the DFD
        ContextDataFlowDiagramUtil contextDFD = TestModels.transform(model);
        assertEquals(1, contextDFD.getContexts().size(), "Exactly one context should be created");
        Context firstContext = contextDFD.getContexts().getFirst();

        // check context
        assertNotNull(firstContext, "Context should not be null");
        assertEquals(1, firstContext.getContextTypes().size());
        ContextType location = firstContext.getContextTypes().getFirst();
        assertEquals("Location", location.getName());
        assertEquals(2, firstContext.getContextDefinitions().size(),
                "OnlineShop should have two node labels: User -> EU and Database -> nonEU");
        assertEquals(2, firstContext.getContextBindings().size());
        assertTrue(firstContext.getContextRequirements().isEmpty());

        // each context value must be bound to the node that had the label, independent of the order
        assertEquals(Map.of("EU", Set.of("User"), "nonEU", Set.of("Database")), DFDAddContextTest.nodeNamesByValue(location));

        TransformationAssertions.assertLabelsRemoved(contextDFD);

        // data labeled Sensitivity = Personal must never reach a node with Location = nonEU
        DFDAddContextTest.assertContextCausesExpectedViolations(example, contextDFD, firstContext);
    }

    // Collects for each value of a context type the names of the nodes bound to it
    private static Map<String, Set<String>> nodeNamesByValue(ContextType contextType) {
        return contextType.getContextValue().stream()
                .collect(Collectors.toMap(ContextValue::getName, value -> value.getContextBinding()
                        .getContextBindingPredicates().stream()
                        .map(predicate -> ((NodeNameContextBindingPredicate) predicate).getName())
                        .collect(Collectors.toSet())));
    }

    /**
     * Transforms IF-Hospital and checks the created Zone context, where many nodes share one value.
     * The context-aware analysis of the result must find the expected violation, and only because of the context.
     */
    @Test
    public void testTransformedHospitalFindsExpectedViolations() {
        // Hospital model from the DataFlowAnalysis example models
        DFDExampleModelResult example = new IFHospitalViolationResult();
        DataFlowDiagramAndDictionary model = TestModels.loadExampleModel(example);

        // create contexts in the DFD
        ContextDataFlowDiagramUtil contextDFD = TestModels.transform(model);
        assertEquals(1, contextDFD.getContexts().size(), "Exactly one context should be created");

        Context firstContext = contextDFD.getContexts().getFirst();

        // check context
        assertEquals(1, firstContext.getContextTypes().size());
        ContextType zone = firstContext.getContextTypes().getFirst();
        assertEquals("Zone", zone.getName());
        assertEquals(14, firstContext.getContextDefinitions().size(),
                "Each of the 14 Hospital nodes should have one Zone label and get its own context application");
        assertEquals(2, firstContext.getContextBindings().size(), "Nodes with the same label should share one binding");
        assertTrue(firstContext.getContextRequirements().isEmpty());

        // only the Attacker is in the attack zone, all other nodes are trusted
        Set<String> trustedNodes = model.dataFlowDiagram().getNodes().stream()
                .map(Node::getEntityName)
                .filter(name -> !name.equals("Attacker"))
                .collect(Collectors.toSet());
        assertEquals(Map.of("Trust", trustedNodes, "Attack", Set.of("Attacker")), DFDAddContextTest.nodeNamesByValue(zone));

        TransformationAssertions.assertLabelsRemoved(contextDFD);

        // data labeled Level = High must never reach a node with Zone = Attack
        DFDAddContextTest.assertContextCausesExpectedViolations(example, contextDFD, firstContext);
    }

    /**
     * Transforms OnlineShop together with the labels that its behaviors always set. Every output pin gets its own
     * data context type, so the two pins of the User keep their different Sensitivity labels. The context-aware
     * analysis of the result must find the expected violation, and only because of the context.
     */
    @Test
    public void testTransformedOnlineShopWithBehaviorsFindsExpectedViolations() {
        DFDExampleModelResult example = new OnlineShopResult();
        DataFlowDiagramAndDictionary model = TestModels.loadExampleModel(example);

        ContextDataFlowDiagramUtil contextDFD = TestModels.transform(model, true);
        Context firstContext = contextDFD.getContexts().getFirst();

        // Location for the nodes as without behaviors, and one context type for each of the four output pins
        assertEquals(5, firstContext.getContextTypes().size());
        assertEquals(2, firstContext.getContextDefinitions().stream().filter(DFDNodeContextApplication.class::isInstance).count());
        assertEquals(6, firstContext.getContextBindings().size(), "Two Location values and one value per output pin");
        assertEquals(Map.of(
                        "User_out_data", Map.of("Sensitivity.Personal", Set.of("User")),
                        "User_out_request", Map.of("Sensitivity.Public", Set.of("User")),
                        "Database_out_items", Map.of("Sensitivity.Public", Set.of("Database")),
                        "encrypt_out_data", Map.of("Encryption.Encrypted", Set.of("encrypt"))),
                DFDAddContextTest.nodeNamesByValueByPin(firstContext));

        TransformationAssertions.assertLabelsRemoved(contextDFD);
        TransformationAssertions.assertBehaviorLabelsRemoved(contextDFD);

        // the Personal data now comes from the context as well
        DFDAddContextTest.assertContextCausesExpectedViolations(example, contextDFD, firstContext);
    }

    /**
     * Transforms IF-Hospital together with the labels that its behaviors always set. The labels that depend on the
     * incoming data must stay in the behaviors. The context-aware analysis of the result must find the expected
     * violation, and only because of the context.
     */
    @Test
    public void testTransformedHospitalWithBehaviorsFindsExpectedViolations() {
        DFDExampleModelResult example = new IFHospitalViolationResult();
        DataFlowDiagramAndDictionary model = TestModels.loadExampleModel(example);

        ContextDataFlowDiagramUtil contextDFD = TestModels.transform(model, true);
        Context firstContext = contextDFD.getContexts().getFirst();

        // Zone for the nodes as without behaviors, and one context type for each of the three set assignments
        assertEquals(4, firstContext.getContextTypes().size());
        assertEquals(14, firstContext.getContextDefinitions().stream().filter(DFDNodeContextApplication.class::isInstance).count());
        assertEquals(Map.of(
                        "Employee_out_PatientList", Map.of("Level.High", Set.of("Employee")),
                        "HospitalApp_out_AppCode", Map.of("Level.Low", Set.of("HospitalApp")),
                        "HospitalApp_out_Policy", Map.of("Level.Low", Set.of("HospitalApp"))),
                DFDAddContextTest.nodeNamesByValueByPin(firstContext));

        TransformationAssertions.assertLabelsRemoved(contextDFD);
        TransformationAssertions.assertBehaviorLabelsRemoved(contextDFD);

        // the eight assignments that depend on the incoming Level keep their labels
        long conditionalAssignmentsWithLabels = contextDFD.getDd().getBehavior().stream()
                .flatMap(behavior -> behavior.getAssignment().stream())
                .filter(assignment -> !AssignmentLabels.isUnconditional(assignment))
                .filter(assignment -> !AssignmentLabels.outputLabels(assignment).isEmpty())
                .count();
        assertEquals(8, conditionalAssignmentsWithLabels);

        DFDAddContextTest.assertContextCausesExpectedViolations(example, contextDFD, firstContext);
    }

    // Collects for each output pin of a data context application the values of its context type, written as Type.Value, with the names of the nodes bound to them
    private static Map<String, Map<String, Set<String>>> nodeNamesByValueByPin(Context context) {
        return context.getContextDefinitions().stream()
                .filter(DFDDataContextApplication.class::isInstance)
                .map(DFDDataContextApplication.class::cast)
                .collect(Collectors.toMap(application -> application.getPin().getEntityName(),
                        application -> DFDAddContextTest.nodeNamesByValue(application.getContextType()).entrySet().stream()
                                .collect(Collectors.toMap(entry -> application.getContextType().getName() + "." + entry.getKey(),
                                        Map.Entry::getValue))));
    }

    // Checks that the analysis of the transformed DFD finds exactly the expected violations of the example model, and that these violations disappear when the analysis runs with an empty context
    private static void assertContextCausesExpectedViolations(DFDExampleModelResult example, ContextDataFlowDiagramUtil contextDFD, Context context) {
        AnalysisConstraint constraint = example.getDSLConstraints().getFirst();

        // analyze the transformed DFD which should find the expected violations with the constraint
        List<DSLResult> violations = constraint.findViolations(TestModels.analyzeWithContext(contextDFD, context));
        assertFalse(violations.isEmpty());
        TransformationAssertions.assertExpectedViolations(example, violations);

        // without the context the nodes have no labels, so the violations must disappear
        Context emptyContext = ContextFactory.eINSTANCE.createContext();
        List<DSLResult> violationsWithoutContext =
                constraint.findViolations(TestModels.analyzeWithContext(contextDFD, emptyContext));
        assertTrue(violationsWithoutContext.isEmpty(), "The violations should come from the context");
    }
}
