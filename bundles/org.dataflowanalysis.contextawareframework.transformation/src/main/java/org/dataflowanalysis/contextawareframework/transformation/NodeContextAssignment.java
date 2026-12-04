package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.dataflowdiagram.Node;

public record NodeContextAssignment(Node node, String contextType, String contextValue) {
}
