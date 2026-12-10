package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

public record NodeContextLabelApplication(Node node, Label label) {
    public String contextType() {
        return ((LabelType) label.eContainer()).getEntityName();
    }

    public String contextValue() {
        return label.getEntityName();
    }
}
