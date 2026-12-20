package org.contextawareframework.transformation.tests.support;

import org.dataflowanalysis.contextawareframework.analysis.resource.ContextAwareResourceProvider;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;

/**
 * Resource provider that uses already loaded (in-memory) models instead of files.
 */
public class ContextAwareModelResourceProvider extends ContextAwareResourceProvider {
    private final DataFlowDiagramAndDictionary model;
    private final Context context;

    /**
     * Creates a provider for models that are already loaded.
     *
     * @param model   the data flow diagram and its data dictionary
     * @param context the context to analyze the diagram with
     */
    public ContextAwareModelResourceProvider(DataFlowDiagramAndDictionary model, Context context) {
        this.model = model;
        this.context = context;
    }

    @Override
    public void loadRequiredResources() {
        // nothing to load, models are already in memory
    }

    @Override
    public DataFlowDiagram getDataFlowDiagram() { return model.dataFlowDiagram(); }

    @Override
    public DataDictionary getDataDictionary() { return model.dataDictionary(); }

    @Override
    public Context getContext() { return context; }
}
