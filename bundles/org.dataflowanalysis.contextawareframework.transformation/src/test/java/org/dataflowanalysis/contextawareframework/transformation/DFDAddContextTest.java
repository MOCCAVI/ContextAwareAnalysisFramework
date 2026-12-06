package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysis;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysisBuilder;
import org.dataflowanalysis.contextawareframework.analysis.resource.ContextAwareResourceProvider;
import org.dataflowanalysis.contextawareframework.analysis.testmodels.Activator;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextType;
import org.dataflowanalysis.contextawareframework.metamodel.Context.NodeNameContextBindingPredicate;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryFactory;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.dataflowdiagramFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class DFDAddContextTest {

    private DFDAddContext transformation;

    @BeforeEach
    public void setUp() {
        this.transformation = new DFDAddContext();
    }

    @Test
    public void testConvertEmptyDFD() {
        // dummy objects for dfd
        DataFlowDiagram dfd = dataflowdiagramFactory.eINSTANCE.createDataFlowDiagram();
        DataDictionary dd = datadictionaryFactory.eINSTANCE.createDataDictionary();

        Context result = transformation.convert(dfd, dd);

        assertNotNull(result, "Context should not be null");
        assertTrue(result.getContextTypes().isEmpty(), "An empty DFD should not create context types");
    }

    @Test
    public void testConvertWithOnlineShopData() {
        // get OnlineShop model data
        ContextAwareDataFlowAnalysis analysis = new ContextAwareDataFlowAnalysisBuilder().standalone()
                .modelProjectName("org.dataflowanalysis.contextawareframework.analysis.testmodels")
                .usePluginActivator(Activator.class)
                .useDataFlowDiagram("models/OnlineShop/default.dataflowdiagram")
                .useDataDictionary("models/OnlineShop/default.datadictionary")
                .useContext("models/OnlineShop/violation.context")
                .build();

        analysis.initializeAnalysis();

        ContextAwareResourceProvider provider = analysis.getResourceProvider();
        DataFlowDiagram dfd = provider.getDataFlowDiagram();
        DataDictionary dd = provider.getDataDictionary();

        Context result = transformation.convert(dfd, dd);

        assertNotNull(result, "Context should not be null");
        assertEquals(1, result.getContextTypes().size());
        ContextType location1 = result.getContextTypes().getFirst();
        assertEquals("Location", location1.getName());
        assertEquals(1, result.getContextDefinitions().size());
        assertEquals("EU", result.getContextBindings().getFirst().getContextValue().getName());
        assertEquals("User", ((NodeNameContextBindingPredicate) location1.getContextValue().getFirst()
                .getContextBinding().getContextBindingPredicates().getFirst()).getName());
    }
}