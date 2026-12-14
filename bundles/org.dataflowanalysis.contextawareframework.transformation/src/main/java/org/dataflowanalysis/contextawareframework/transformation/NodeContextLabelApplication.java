package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

/**
 * A label of a node that should be moved into a context.
 *
 * @param node  the node that has the label
 * @param label the label, which becomes a context value
 */
public record NodeContextLabelApplication(Node node, Label label) implements ContextLabelApplication {
}
