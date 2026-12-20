package org.dataflowanalysis.contextawareframework.transformation.label;

import org.dataflowanalysis.contextawareframework.transformation.label.ContextLabelApplication.BehaviorContextLabelApplication;
import org.dataflowanalysis.contextawareframework.transformation.label.ContextLabelApplication.NodeContextLabelApplication;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.dfd.datadictionary.AbstractAssignment;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the labels of a DFD that should be moved into a context.
 */
public class ContextLabelFinder {
    /**
     * Identify the labels which are context-dependent and their application to DFD components, without the labels
     * of behaviors.
     *
     * @param model the data flow diagram whose labels are searched, and its data dictionary
     * @return one application for each label of each node
     * @see #findContextLabelApplications(DataFlowDiagramAndDictionary, boolean)
     */
    public List<ContextLabelApplication> findContextLabelApplications(DataFlowDiagramAndDictionary model) {
        return findContextLabelApplications(model, false);
    }

    /**
     * Identify the labels which are context-dependent and their application to DFD components.
     * <p>
     * Currently, every node label is treated as context-dependent. With {@code includeBehaviors}, so is every label
     * that a behavior sets independent of the incoming data, see {@link AssignmentLabels#isUnconditional}, unless a
     * later assignment of the behavior may remove it again. Labels that depend on the incoming data stay in the
     * behavior.
     *
     * @param model            the data flow diagram whose labels are searched, and its data dictionary
     * @param includeBehaviors whether the labels set by behaviors are searched as well
     * @return one application for each label of each node, followed by one for each label set by a behavior
     */
    public List<ContextLabelApplication> findContextLabelApplications(DataFlowDiagramAndDictionary model,
            boolean includeBehaviors) {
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

        if (includeBehaviors) {
            for (Node node : dfdNodes) {
                addBehaviorLabelApplications(node, applications);
            }
        }

        return applications;
    }

    // Adds the labels that the behavior of the node always sets and that no later assignment can remove again
    private void addBehaviorLabelApplications(Node node, List<ContextLabelApplication> applications) {
        if (node.getBehavior() == null) {
            return;
        }

        List<AbstractAssignment> assignments = node.getBehavior().getAssignment();
        for (int i = 0; i < assignments.size(); i++) {
            AbstractAssignment assignment = assignments.get(i);
            if (!AssignmentLabels.isUnconditional(assignment)) {
                continue;
            }

            for (Label label : AssignmentLabels.outputLabels(assignment)) {
                if (!AssignmentLabels.isRemovedLater(assignments, i, label)) {
                    applications.add(new BehaviorContextLabelApplication(node, assignment, label));
                }
            }
        }
    }
}
