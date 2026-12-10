package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

import java.util.ArrayList;
import java.util.List;

public class ContextLabelFinder {
    /**
     * Identify the labels which are context-dependent and their application to DFD components.
     *
     * @param dfd
     * @param dataDictionary
     * @return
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
