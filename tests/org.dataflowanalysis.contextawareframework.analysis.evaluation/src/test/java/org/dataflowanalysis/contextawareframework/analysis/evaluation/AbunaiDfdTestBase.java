package org.dataflowanalysis.contextawareframework.analysis.evaluation;

import dev.abunai.confidentiality.analysis.testmodels.Activator;
import org.apache.log4j.Logger;
import org.dataflowanalysis.analysis.core.AbstractVertex;
import org.dataflowanalysis.analysis.core.DataCharacteristic;
import org.dataflowanalysis.analysis.dfd.core.DFDCharacteristicValue;
import org.dataflowanalysis.analysis.utils.LoggerManager;
import org.dataflowanalysis.contextawareframework.abunai2context.Abunai2Context;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysis;
import org.dataflowanalysis.contextawareframework.analysis.core.ContextAwareFlowGraphCollection;

import java.util.List;

/**
 * Base class for the tests integrating the DFD uncertainty models of ABUNAI.
 * <p/>
 * The tests mirror the tests of ABUNAI (dev.abunai.confidentiality.analysis.tests.dfd) and the results
 * are expected to be identical: each uncertainty scenario corresponds to one explored context state and
 * the violations found in the explored context states correspond to the violations found in ABUNAI's
 * uncertain states.
 */
public abstract class AbunaiDfdTestBase {
    protected static final String MODEL_PROJECT_NAME = "dev.abunai.confidentiality.analysis.testmodels";

    protected final Logger logger = LoggerManager.getLogger(this.getClass());

    /**
     * Transforms the given ABUNAI uncertainty model into a context-aware data flow analysis, explores
     * all context states, and evaluates the resulting transpose flow graphs.
     * @param folderName Name of the model folder below 'models/dfd'
     * @param filesName Name of the model files (without extension)
     * @return Returns the evaluated collection of context-aware transpose flow graphs
     */
    protected ContextAwareFlowGraphCollection exploreUncertainty(String folderName, String filesName) {
        Abunai2Context converter = new Abunai2Context();
        ContextAwareDataFlowAnalysis analysis = converter.buildDataFlowAnalysis(Activator.class,
                MODEL_PROJECT_NAME,
                String.format("models/dfd/%s/%s.dataflowdiagram", folderName, filesName),
                String.format("models/dfd/%s/%s.datadictionary", folderName, filesName),
                String.format("models/dfd/%s/%s.uncertainty", folderName, filesName));
        analysis.initializeAnalysis();

        ContextAwareFlowGraphCollection flowGraphs = analysis.findFlowGraphs();
        ContextAwareFlowGraphCollection extendedFlowGraphs = flowGraphs.exploreContext();
        extendedFlowGraphs.evaluate();
        return extendedFlowGraphs;
    }

    protected List<String> retrieveNodeLabels(AbstractVertex<?> vertex) {
        return vertex.getAllVertexCharacteristics().stream()
                .map(DFDCharacteristicValue.class::cast)
                .map(DFDCharacteristicValue::getValueName)
                .toList();
    }

    protected List<String> retrieveDataLabels(AbstractVertex<?> vertex) {
        return vertex.getAllIncomingDataCharacteristics().stream()
                .map(DataCharacteristic::getAllCharacteristics)
                .flatMap(List::stream)
                .map(DFDCharacteristicValue.class::cast)
                .map(DFDCharacteristicValue::getValueName)
                .toList();
    }
}