package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.*;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

/**
 * This class provides functionality to remove the context from a DFD by turning it back into node labels.
 * It is the inverse of {@link DFDAddContext}.
 */
public class DFDRemoveContext {

    /**
     * Puts the labels described by the first context back onto the nodes of the DFD.
     * <p>
     * Note: the DFD of {@code contextDFD} is modified in place. Afterwards it contains both the labels and the context,
     * so it should not be analyzed together with that context again.
     *
     * @param contextDFD the transformed DFD with at least one context
     * @return the model of {@code contextDFD}, now with the restored node labels
     * @throws UnsupportedOperationException if the context contains applications or predicates
     *                                       that {@link DFDAddContext} does not create
     * @throws IllegalStateException         if a context value has no matching label in the data dictionary
     */
    public DFDModel createDataFlowDiagram(ContextDataFlowDiagramUtil contextDFD) {
        Context context = contextDFD.getContexts().getFirst();
        DataDictionary dd = contextDFD.getDd();

        for (ContextApplication application : context.getContextDefinitions()) {
            switch (application) {
                case DFDNodeContextApplication nodeApplication -> addNodeLabels(nodeApplication, dd);
                // TODO: also integrate behaviors
                case DFDDataContextApplication dataApplication -> { }
                // TODO: magic string?
                default -> throw new UnsupportedOperationException("No such context application supported: " + application);
            }

            /*
            if (!(application instanceof DFDNodeContextApplication nodeApplication)) {
                throw new UnsupportedOperationException("Only node context applications can be turned into labels: " + application);
            }

            addNodeLabels(nodeApplication, dd);
             */
        }

        return contextDFD.getModel();
    }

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


    /**
     * Checks whether the binding of the context value contains the name of the node.
     *
     * @param contextValue the context value
     * @param node         the node
     * @return {@code true} if the value is bound to the node
     */
    private boolean labelIsBoundToNode(ContextValue contextValue, Node node) {
        ContextBinding binding = contextValue.getContextBinding();

        // no binding with this node at all
        if (binding == null) {
            return false;
        }

        for (ContextBindingPredicate predicate : binding.getContextBindingPredicates()) {
            if (!(predicate instanceof NodeNameContextBindingPredicate nodeNamePredicate)) {
                // throw new UnsupportedOperationException("Only node name predicates can be turned into labels: " + predicate);
                // skip the behaviors for now
                // TODO: integrate behaviors here
                continue;
            }

            // predicate has the node name
            if (nodeNamePredicate.getName().equals(node.getEntityName())) {
                return true;
            }
        }

        return false;
    }

    /**
     * Finds the label in the data dictionary that belongs to the context value.
     *
     * @param dd           the data dictionary containing the labels
     * @param contextType  the context type, named like the label type
     * @param contextValue the context value, named like the label
     * @return the original label
     * @throws IllegalStateException if the data dictionary has no such label
     */
    private Label findLabel(DataDictionary dd, ContextType contextType, ContextValue contextValue) {
        // reuse the original label, DFDAddContext leaves the data dictionary unchanged
        for (LabelType labelType : dd.getLabelTypes()) {
            if (labelType.getEntityName().equals(contextType.getName())) {
                for (Label label : labelType.getLabel()) {
                    if (label.getEntityName().equals(contextValue.getName())) {
                        return label;
                    }
                }
            }
        }
        // TODO: magic strings?
        throw new IllegalStateException("The data dictionary has no label " + contextType.getName() + "." + contextValue.getName());
    }

    /**
     * Adds the label to the node, if the node does not have it yet.
     *
     * @param node  the node
     * @param label the label to add
     */
    private void addLabelIfMissing(Node node, Label label) {
        // only add the label, if the node does not have it already
        if (!node.getProperties().contains(label)) {
            node.getProperties().add(label);
        }
    }
}
