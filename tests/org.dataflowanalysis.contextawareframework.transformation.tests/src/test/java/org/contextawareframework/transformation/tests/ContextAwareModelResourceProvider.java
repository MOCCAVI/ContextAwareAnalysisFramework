package org.contextawareframework.transformation.tests;

import org.dataflowanalysis.contextawareframework.analysis.resource.ContextAwareResourceProvider;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;

/**
 * Resource provider that uses already loaded (in-memory) models instead of files.
 */
public class ContextAwareModelResourceProvider extends ContextAwareResourceProvider {
    private final DataFlowDiagram dataFlowDiagram;
    private final DataDictionary dataDictionary;
    private final Context context;

    /**
     * Creates a provider for models that are already loaded.
     *
     * @param dataFlowDiagram the data flow diagram
     * @param dataDictionary  the data dictionary referenced by the diagram
     * @param context         the context to analyze the diagram with
     */
    public ContextAwareModelResourceProvider(DataFlowDiagram dataFlowDiagram,
                                             DataDictionary dataDictionary, Context context) {
        this.dataFlowDiagram = dataFlowDiagram;
        this.dataDictionary = dataDictionary;
        this.context = context;
    }

    @Override
    public void loadRequiredResources() {
        // nothing to load, models are already in memory
    }

    @Override
    public DataFlowDiagram getDataFlowDiagram() { return dataFlowDiagram; }

    @Override
    public DataDictionary getDataDictionary() { return dataDictionary; }

    @Override
    public Context getContext() { return context; }
}
