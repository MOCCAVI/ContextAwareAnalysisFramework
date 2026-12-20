package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.transformation.ContextLabelApplication.NodeContextLabelApplication;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the labels of a DFD that should be moved into a context.
 */
public class ContextLabelFinder {
    /**
     * Identify the labels which are context-dependent and their application to DFD components.
     * <p>
     * Currently, every node label is treated as context-dependent. Behavior labels are not searched yet.
     *
     * @param model the data flow diagram whose labels are searched, and its data dictionary
     * @return one application for each label of each node
     */
    public List<ContextLabelApplication> findContextLabelApplications(DataFlowDiagramAndDictionary model) {
        // some magic to identify the labels
        List<ContextLabelApplication> applications = new ArrayList<>();

        // temporarily put ALL node labels in the list
        List<Node> dfdNodes = model.dataFlowDiagram().getNodes();
        for (Node node : dfdNodes) {
            for (Label label : node.getProperties()) {
                NodeContextLabelApplication application = new NodeContextLabelApplication(node, label);
                applications.add(application);
            }
        }

        // TODO: add behaviors here too

        return applications;
    }
}
