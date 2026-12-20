package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;

import java.util.ArrayList;
import java.util.List;

/**
 * A data flow diagram whose labels were moved into contexts, together with its data dictionary and contexts.
 */
public class ContextDataFlowDiagramUtil {
    private final DataFlowDiagramAndDictionary model;
    private final List<Context> contexts;

    /**
     * Creates a context data flow diagram.
     *
     * @param model    the data flow diagram and its data dictionary
     * @param contexts the contexts of the diagram; the list is copied
     */
    public ContextDataFlowDiagramUtil(DataFlowDiagramAndDictionary model, List<Context> contexts) {
        this.model = model;
        this.contexts = new ArrayList<>(contexts);
    }

    /**
     * Returns the contexts of the diagram.
     *
     * @return the contexts, e.g. one per context variant
     */
    public List<Context> getContexts() {
        return contexts;
    }

    /**
     * Adds another context to the diagram.
     *
     * @param context the context to add
     */
    public void addContext(Context context) {
        contexts.add(context);
    }

    /**
     * Returns the data flow diagram together with its data dictionary.
     *
     * @return the model
     */
    public DataFlowDiagramAndDictionary getModel() {
        return model;
    }

    /**
     * Returns the data flow diagram. Shortcut for {@code getModel().dataFlowDiagram()}.
     *
     * @return the data flow diagram
     */
    public DataFlowDiagram getDfd() {
        return model.dataFlowDiagram();
    }

    /**
     * Returns the data dictionary referenced by the diagram. Shortcut for {@code getModel().dataDictionary()}.
     *
     * @return the data dictionary
     */
    public DataDictionary getDd() {
        return model.dataDictionary();
    }
}
