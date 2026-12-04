package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysis;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysisBuilder;
import org.dataflowanalysis.contextawareframework.analysis.resource.ContextAwareResourceProvider;
import org.dataflowanalysis.contextawareframework.analysis.testmodels.Activator;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryFactory;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;
import org.dataflowanalysis.dfd.dataflowdiagram.dataflowdiagramFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class DFDAddContextTest {

    private DFDAddContext transformation;
    private ContextAwareDataFlowAnalysis analysis;
    private DataFlowDiagram dfd;
    private DataDictionary dd;

    @BeforeEach
    public void setUp() {
        this.transformation = new DFDAddContext();
        this.analysis = new ContextAwareDataFlowAnalysisBuilder().standalone()
                .modelProjectName("org.dataflowanalysis.contextawareframework.analysis.testmodels")
                .usePluginActivator(Activator.class)
                .useDataFlowDiagram("models/OnlineShop/default.dataflowdiagram")
                .useDataDictionary("models/OnlineShop/default.datadictionary")
                .useContext("models/OnlineShop/violation.context")
                .build();

        this.analysis.initializeAnalysis();

        ContextAwareResourceProvider provider = analysis.getResourceProvider();
        this.dfd = provider.getDataFlowDiagram();
        this.dd = provider.getDataDictionary();
    }

    @Test
    public void testConvertEmptyDFD() {
        // Dummy-Objekte für DFD und DataDictionary erstellen
        DataFlowDiagram dfd = dataflowdiagramFactory.eINSTANCE.createDataFlowDiagram();
        DataDictionary dd = datadictionaryFactory.eINSTANCE.createDataDictionary();

        // Leere Liste an Nodes mit kontextabhängigen Labels übergeben
        List<NodeContextAssignment> nodeContextAssignments = Collections.emptyList();

        // Transformation aufrufen
        Context result = transformation.convert(dfd, dd, nodeContextAssignments);

        // Überprüfen, ob das Ergebnis den Erwartungen entspricht
        assertNotNull(result, "Context should not be null");
        assertTrue(result.getContextTypes().isEmpty(), "An empty DFD should not create context types");
    }

    @Test
    public void testConvertWithOnlineShopData() {
        // Leere Liste an Nodes mit kontextabhängigen Labels übergeben
        List<NodeContextAssignment> nodeContextAssignments = Collections.emptyList();

        // Transformation aufrufen
        Context result = transformation.convert(this.dfd, this.dd, nodeContextAssignments);

        assertNotNull(result, "Context should not be null");
        assertTrue(result.getContextTypes().isEmpty(), "An empty DFD should not create context types");
    }

    @Test
    public void testConvertWithAssignments() {
        // Dummy-DFD und Dictionary erstellen
        DataFlowDiagram dfd = dataflowdiagramFactory.eINSTANCE.createDataFlowDiagram();
        DataDictionary dd = datadictionaryFactory.eINSTANCE.createDataDictionary();

        // Dummy-Knoten erstellen
        Node userNode = dataflowdiagramFactory.eINSTANCE.createExternal();
        userNode.setEntityName("User");
        dfd.getNodes().add(userNode);

        // Records befüllen
        // Knoten "User" hat den Kontext "Sensitivity" mit dem Wert "Personal"
        NodeContextAssignment assignment1 = new NodeContextAssignment(userNode, "Sensitivity", "Personal");

        // Knoten "User" hat außerdem den Kontext "Location" mit dem Wert "Germany"
        NodeContextAssignment assignment2 = new NodeContextAssignment(userNode, "Location", "Germany");

        // kontextabhängige Label in Knoten
        List<NodeContextAssignment> assignments = List.of(assignment1, assignment2);

        // Transformation aufrufen
        Context result = transformation.convert(dfd, dd, assignments);

        // Prüfen, ob der Kontext erstellt wurde
        assertNotNull(result, "Context should not be null");
    }
}