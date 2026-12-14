package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the node labels of a DFD that should be moved into a context.
 */
public class ContextLabelFinder {
    /**
     * Identify the labels which are context-dependent and their application to DFD components.
     * <p>
     * Currently, every node label is treated as context-dependent.
     *
     * @param model the data flow diagram whose node labels are searched, and its data dictionary
     * @return one application for each label of each node
     */
    public List<NodeContextLabelApplication> findContextLabelApplications(DFDModel model) {
        // some magic to identify the labels
        List<NodeContextLabelApplication> applications = new ArrayList<>();

        // temporarily put ALL node labels in the list
        List<Node> dfdNodes = model.dfd().getNodes();
        for (Node node : dfdNodes) {
            for (Label label : node.getProperties()) {
                NodeContextLabelApplication application = new NodeContextLabelApplication(node, label);
                applications.add(application);
            }
        }

        return applications;
    }
}
