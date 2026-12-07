package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;

import java.util.ArrayList;
import java.util.List;

public class ContextDataFlowDiagram {
    private final List<Context> contexts;
    private final DataFlowDiagram dfd;
    private final DataDictionary dd;

    public ContextDataFlowDiagram(DataFlowDiagram dfd, DataDictionary dd, List<Context> contexts) {
        this.dfd = dfd;
        this.dd = dd;
        this.contexts = new ArrayList<>(contexts);
    }

    public List<Context> getContexts() {
        return contexts;
    }

    public void addContext(Context context) {
        contexts.add(context);
    }

    public DataFlowDiagram getDfd() {
        return dfd;
    }

    public DataDictionary getDd() {
        return dd;
    }
}
