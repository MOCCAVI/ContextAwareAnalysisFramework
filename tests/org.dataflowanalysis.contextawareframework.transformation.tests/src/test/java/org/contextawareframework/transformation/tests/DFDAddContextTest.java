package org.contextawareframework.transformation.tests;

import org.dataflowanalysis.analysis.core.AbstractVertex;
import org.dataflowanalysis.analysis.dfd.DFDConfidentialityAnalysis;
import org.dataflowanalysis.analysis.dfd.DFDDataFlowAnalysisBuilder;
import org.dataflowanalysis.analysis.dfd.resource.DFDURIResourceProvider;
import org.dataflowanalysis.analysis.dsl.AnalysisConstraint;
import org.dataflowanalysis.analysis.dsl.result.DSLResult;
import org.dataflowanalysis.analysis.utils.ResourceUtils;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysis;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysisBuilder;
import org.dataflowanalysis.contextawareframework.analysis.core.ContextAwareFlowGraphCollection;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextType;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextValue;
import org.dataflowanalysis.contextawareframework.metamodel.Context.NodeNameContextBindingPredicate;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagram;
import org.dataflowanalysis.contextawareframework.transformation.DFDAddContext;
import org.dataflowanalysis.contextawareframework.transformation.ContextLabelFinder;
import org.dataflowanalysis.contextawareframework.transformation.NodeContextLabelApplication;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryFactory;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.dataflowdiagramFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.examplemodels.results.ExpectedViolation;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.IFHospitalViolationResult;
import org.dataflowanalysis.examplemodels.results.dfd.scenarios.OnlineShopResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class DFDAddContextTest {

    private DFDAddContext addContext;
    private ContextLabelFinder findContextLabels;


    @BeforeEach
    public void setUp() {
        this.addContext = new DFDAddContext();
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

        assertNotNull(firstContext, "Context should not be null");
        assertTrue(firstContext.getContextTypes().isEmpty(), "An empty DFD should not create context types");
    }

    @Test
    public void testConvertOnlineShopDataWithoutContext() {
        // OnlineShop model from the DataFlowAnalysis example models
        DFDExampleModelResult example = new OnlineShopResult();

        // create own provider
        var provider = new DFDURIResourceProvider(
                ResourceUtils.createRelativePluginURI(example.getDataFlowDiagram(), example.getModelProjectName()),
                ResourceUtils.createRelativePluginURI(example.getDataDictionary(), example.getModelProjectName()));

        // get OnlineShop model data using custom provider
        DFDConfidentialityAnalysis analysis = new DFDDataFlowAnalysisBuilder().standalone()
                .modelProjectName(example.getModelProjectName())
                .usePluginActivator(example.getPluginActivator())
                .useCustomResourceProvider(provider)
                .build();

        analysis.initializeAnalysis();

        // get the DataFlowDiagram and the DataDictionary
        DataFlowDiagram dfd = provider.getDataFlowDiagram();
        DataDictionary dd = provider.getDataDictionary();

        // create contexts in the DFD
        List<NodeContextLabelApplication> applications = findContextLabels.findContextLabelApplications(dfd, dd);
        ContextDataFlowDiagram contextDFD = addContext.createContextDataFlowDiagram(dfd, dd, applications);
        Context firstContext = contextDFD.getContexts().getFirst();

        // check context
        assertNotNull(firstContext, "Context should not be null");
        assertEquals(1, firstContext.getContextTypes().size());
        ContextType location = firstContext.getContextTypes().getFirst();
        assertEquals("Location", location.getName());
        assertEquals(List.of("EU", "nonEU"),
                location.getContextValue().stream().map(ContextValue::getName).toList());
        assertEquals(2, firstContext.getContextDefinitions().size());
        assertEquals("User", nodeNameOf(location.getContextValue().get(0)));
        assertEquals("Database", nodeNameOf(location.getContextValue().get(1)));

        // analyze the transformed DFD which should find a violation with the constraint
        var contextProvider = new ContextAwareModelResourceProvider(
                contextDFD.getDfd(), contextDFD.getDd(), firstContext);

        ContextAwareDataFlowAnalysis contextAnalysis = new ContextAwareDataFlowAnalysisBuilder().standalone()
                .modelProjectName(example.getModelProjectName())
                .usePluginActivator(example.getPluginActivator())
                .useCustomResourceProvider(contextProvider)
                .build();

        contextAnalysis.initializeAnalysis();

        ContextAwareFlowGraphCollection flowGraphs = contextAnalysis.findFlowGraphs();
        flowGraphs.evaluate();

        // data labeled Sensitivity = Personal must never reach a node with Location = nonEU
        AnalysisConstraint constraint = example.getDSLConstraints().getFirst();

        List<DSLResult> violations = constraint.findViolations(flowGraphs);
        assertFalse(violations.isEmpty());
        assertExpectedViolations(example, violations);
    }

    private static String nodeNameOf(ContextValue value) {
        return ((NodeNameContextBindingPredicate) value.getContextBinding()
                .getContextBindingPredicates().getFirst()).getName();
    }

    private static void assertExpectedViolations(DFDExampleModelResult example, List<DSLResult> violations) {
        List<AbstractVertex<?>> violatingVertices = violations.stream()
                .<AbstractVertex<?>>flatMap(result -> result.getMatchedVertices().stream())
                .toList();

        for (ExpectedViolation expected : example.getExpectedViolations()) {
            assertTrue(violatingVertices.stream().anyMatch(vertex -> expected.getIdentifier().matches(vertex)),
                    "Missing expected violation: " + expected);
        }
        for (AbstractVertex<?> vertex : violatingVertices) {
            assertTrue(example.getExpectedViolations().stream()
                            .anyMatch(expected -> expected.getIdentifier().matches(vertex)),
                    "Unexpected violation at " + vertex);
        }
    }

    @Test
    public void testConvertHospitalViolationWithoutContext() {
        // Hospital model from the DataFlowAnalysis example models
        DFDExampleModelResult example = new IFHospitalViolationResult();

        // create own provider
        var provider = new DFDURIResourceProvider(
                ResourceUtils.createRelativePluginURI(example.getDataFlowDiagram(), example.getModelProjectName()),
                ResourceUtils.createRelativePluginURI(example.getDataDictionary(), example.getModelProjectName()));

        // get Hospital model data using custom provider
        DFDConfidentialityAnalysis analysis = new DFDDataFlowAnalysisBuilder().standalone()
                .modelProjectName(example.getModelProjectName())
                .usePluginActivator(example.getPluginActivator())
                .useCustomResourceProvider(provider)
                .build();

        analysis.initializeAnalysis();

        // get the DataFlowDiagram and the DataDictionary
        DataFlowDiagram dfd = provider.getDataFlowDiagram();
        DataDictionary dd = provider.getDataDictionary();

        List<NodeContextLabelApplication>  applications = findContextLabels.findContextLabelApplications(dfd, dd);
        ContextDataFlowDiagram contextDFD = addContext.createContextDataFlowDiagram(dfd, dd, applications);
    }
}
