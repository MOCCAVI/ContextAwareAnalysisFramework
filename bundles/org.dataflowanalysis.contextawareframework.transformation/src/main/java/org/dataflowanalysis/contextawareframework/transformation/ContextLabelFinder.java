package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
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
     * @param dfd            the data flow diagram whose node labels are searched
     * @param dataDictionary the data dictionary containing the labels
     * @return one application for each label of each node
     */
    public List<NodeContextLabelApplication> findContextLabelApplications(DataFlowDiagram dfd, DataDictionary dataDictionary) {
        // some magic to identify the labels
        List<NodeContextLabelApplication> applications = new ArrayList<>();

        // temporarily put ALL node labels in the list
        List<Node> dfdNodes = dfd.getNodes();
        for (Node node : dfdNodes) {
            for (Label label : node.getProperties()) {
                NodeContextLabelApplication application = new NodeContextLabelApplication(node, label);
                applications.add(application);
            }
        }

        return applications;
    }
}
