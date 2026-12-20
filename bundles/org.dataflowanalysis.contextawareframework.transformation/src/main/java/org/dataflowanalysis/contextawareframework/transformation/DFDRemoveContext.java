package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.*;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.dfd.datadictionary.AbstractAssignment;
import org.dataflowanalysis.dfd.datadictionary.Behavior;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.datadictionary.Pin;
import org.dataflowanalysis.dfd.datadictionary.SetAssignment;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryFactory;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;
import org.eclipse.emf.ecore.util.EcoreUtil;

import java.util.List;

/**
 * This class provides functionality to remove the context from a DFD by turning it back into labels of nodes and
 * behaviors.
 * It is the inverse of {@link DFDAddContext}.
 */
public class DFDRemoveContext {

    /**
     * Puts the labels described by the first context back onto the nodes and behaviors of the DFD.
     * <p>
     * A value of a data context application is put back into the last assignment of the behavior that sets labels on
     * the pin independent of the incoming data. If a later assignment could remove it there, or there is no such
     * assignment, a new {@link SetAssignment} sets it at the end of the behavior, where the analysis adds it, too.
     * <p>
     * Note: the DFD and data dictionary of {@code contextDFD} are modified in place. Afterwards they contain both the
     * labels and the context, so they should not be analyzed together with that context again.
     * <p>
     * Binding predicates other than node names are skipped for now, so values bound only by them, or not bound at
     * all like the ones of {@link ContextVariantGenerator#unbindContextTypes}, are not restored.
     *
     * @param contextDFD the transformed DFD with at least one context
     * @return the model of {@code contextDFD}, now with the restored labels
     * @throws UnsupportedOperationException if the context contains a context application that is neither a node
     *                                       nor a data context application
     * @throws IllegalStateException         if a context value has no matching label in the data dictionary
     */
    public DataFlowDiagramAndDictionary retransformToOriginalDFD(ContextDataFlowDiagramUtil contextDFD) {
        Context context = contextDFD.getContexts().getFirst();
        DataDictionary dd = contextDFD.getDd();

        for (ContextApplication application : context.getContextDefinitions()) {
            switch (application) {
                case DFDNodeContextApplication nodeApplication -> addNodeLabels(nodeApplication, dd);
                case DFDDataContextApplication dataApplication -> addBehaviorLabels(dataApplication, contextDFD.getDfd(), dd);
                default -> throw new UnsupportedOperationException("No such context application supported: " + application);
            }
        }

        return contextDFD.getModel();
    }

    // Add the missing node labels to the dfd again
    private void addNodeLabels(DFDNodeContextApplication nodeApplication, DataDictionary dd) {
        Node node = nodeApplication.getNode();
        ContextType contextType = nodeApplication.getContextType();

        // add the label of every value of the context type that is bound to the node
        for (ContextValue contextValue : contextType.getContextValue()) {
            if (labelIsBoundToNode(contextValue, node)) {
                addLabelIfMissing(node, findLabel(dd, contextType, contextValue));
            }
        }
    }

    // Add the missing labels that the behavior sets on the output pin to the data dictionary again
    private void addBehaviorLabels(DFDDataContextApplication dataApplication, DataFlowDiagram dfd, DataDictionary dd) {
        Behavior behavior = dataApplication.getBehavior();
        ContextType contextType = dataApplication.getContextType();
        List<Node> nodesWithBehavior = dfd.getNodes().stream()
                .filter(node -> node.getBehavior() == behavior)
                .toList();

        // add the label of every value of the context type that is bound to a node with the behavior
        for (ContextValue contextValue : contextType.getContextValue()) {
            if (nodesWithBehavior.stream().anyMatch(node -> labelIsBoundToNode(contextValue, node))) {
                addOutputLabelIfMissing(behavior, dataApplication.getPin(), findLabel(dd, contextType, contextValue));
            }
        }
    }

    // Adds the label to the last assignment that always sets labels on the pin, or to a new set assignment at the end of the behavior, if none exists or a later assignment could remove the label
    private void addOutputLabelIfMissing(Behavior behavior, Pin pin, Label label) {
        List<AbstractAssignment> assignments = behavior.getAssignment();
        for (int i = assignments.size() - 1; i >= 0; i--) {
            AbstractAssignment assignment = assignments.get(i);
            if (assignment.getOutputPin() == pin && AssignmentLabels.isUnconditional(assignment)) {
                if (AssignmentLabels.isRemovedLater(assignments, i, label)) {
                    break;
                }
                List<Label> outputLabels = AssignmentLabels.outputLabels(assignment);
                if (!outputLabels.contains(label)) {
                    outputLabels.add(label);
                }
                return;
            }
        }

        SetAssignment setAssignment = datadictionaryFactory.eINSTANCE.createSetAssignment();
        setAssignment.setId(EcoreUtil.generateUUID());
        setAssignment.setOutputPin(pin);
        setAssignment.getOutputLabels().add(label);
        assignments.add(setAssignment);
    }

    // Checks whether the binding of the context value contains the name of the node
    private boolean labelIsBoundToNode(ContextValue contextValue, Node node) {
        ContextBinding binding = contextValue.getContextBinding();

        // no binding with this node at all
        if (binding == null) {
            return false;
        }

        for (ContextBindingPredicate predicate : binding.getContextBindingPredicates()) {
            if (!(predicate instanceof NodeNameContextBindingPredicate nodeNamePredicate)) {
                // TODO: other predicates, e.g. flow names, are not supported yet
                continue;
            }

            // predicate has the node name
            if (nodeNamePredicate.getName().equals(node.getEntityName())) {
                return true;
            }
        }

        return false;
    }

    // Finds the label in the data dictionary that belongs to the context value
    private Label findLabel(DataDictionary dd, ContextType contextType, ContextValue contextValue) {
        // reuse the original label, DFDAddContext keeps the label types of the data dictionary
        for (LabelType labelType : dd.getLabelTypes()) {
            if (labelType.getEntityName().equals(contextType.getName())) {
                for (Label label : labelType.getLabel()) {
                    if (label.getEntityName().equals(contextValue.getName())) {
                        return label;
                    }
                }
            }
        }
        throw new IllegalStateException("The data dictionary has no label " + contextType.getName() + "." + contextValue.getName());
    }

    private void addLabelIfMissing(Node node, Label label) {
        // only add the label, if the node does not have it already
        if (!node.getProperties().contains(label)) {
            node.getProperties().add(label);
        }
    }
}
