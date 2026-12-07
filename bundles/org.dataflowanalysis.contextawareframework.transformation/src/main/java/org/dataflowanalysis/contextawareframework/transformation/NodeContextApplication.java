package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.dataflowdiagram.Node;

public record NodeContextApplication(Node node, String contextType, String contextValue) {
}
