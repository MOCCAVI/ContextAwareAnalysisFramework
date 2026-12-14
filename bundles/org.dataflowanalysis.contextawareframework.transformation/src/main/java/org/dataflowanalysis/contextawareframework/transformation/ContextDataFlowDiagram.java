package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;

import java.util.ArrayList;
import java.util.List;

/**
 * A data flow diagram whose node labels were moved into contexts, together with its data dictionary and contexts.
 */
public class ContextDataFlowDiagram {
    private final DataFlowDiagram dfd;
    private final DataDictionary dd;
    private final List<Context> contexts;

    /**
     * Creates a context data flow diagram.
     *
     * @param dfd      the data flow diagram
     * @param dd       the data dictionary referenced by the diagram
     * @param contexts the contexts of the diagram; the list is copied
     */
    public ContextDataFlowDiagram(DataFlowDiagram dfd, DataDictionary dd, List<Context> contexts) {
        this.dfd = dfd;
        this.dd = dd;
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
     * Returns the data flow diagram.
     *
     * @return the data flow diagram
     */
    public DataFlowDiagram getDfd() {
        return dfd;
    }

    /**
     * Returns the data dictionary referenced by the diagram.
     *
     * @return the data dictionary
     */
    public DataDictionary getDd() {
        return dd;
    }
}
