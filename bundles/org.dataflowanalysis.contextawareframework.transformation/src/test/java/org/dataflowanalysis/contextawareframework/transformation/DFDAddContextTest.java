package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryFactory;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.dataflowdiagramFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class DFDAddContextTest {

    private DFDAddContext transformation;

    @BeforeEach
    public void setUp() {
        transformation = new DFDAddContext();
    }

    @Test
    public void testConvertEmptyDFD() {
        // 1. Dummy-Objekte erstellen
        DataFlowDiagram dfd = dataflowdiagramFactory.eINSTANCE.createDataFlowDiagram();;
        DataDictionary dict = datadictionaryFactory.eINSTANCE.createDataDictionary();

        // 2. Ein leeres Set an Kontext-Label-Typen übergeben
        Set<String> contextLabelTypes = Collections.emptySet();

        // 3. Transformation aufrufen
        Context result = transformation.convert(dfd, dict, contextLabelTypes, false);

        // 4. Überprüfen, ob das Ergebnis den Erwartungen entspricht
        assertNotNull(result, "Context should not be null");
        assertTrue(result.getContextTypes().isEmpty(), "An empty DFD should not create context types");
    }
}