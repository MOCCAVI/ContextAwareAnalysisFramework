package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

/**
 * A label of a node that should be moved into a context.
 *
 * @param node  the node that has the label
 * @param label the label, which becomes a context value
 */
public record NodeContextLabelApplication(Node node, Label label) {
    /**
     * Returns the name of the context type, which is the name of the label type.
     *
     * @return the name of the label type, e.g. {@code Location}
     */
    public String contextType() {
        return ((LabelType) label.eContainer()).getEntityName();
    }

    /**
     * Returns the name of the context value, which is the name of the label.
     *
     * @return the name of the label, e.g. {@code nonEU}
     */
    public String contextValue() {
        return label.getEntityName();
    }
}
