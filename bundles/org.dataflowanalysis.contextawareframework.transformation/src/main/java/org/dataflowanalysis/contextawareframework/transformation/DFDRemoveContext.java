package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextApplication;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextBinding;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextBindingPredicate;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextType;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextValue;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDNodeContextApplication;
import org.dataflowanalysis.contextawareframework.metamodel.Context.NodeNameContextBindingPredicate;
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
     * @return the DFD with the restored node labels together with its data dictionary
     * @throws UnsupportedOperationException if the context contains applications or predicates
     *                                       that {@link DFDAddContext} does not create
     * @throws IllegalStateException         if a context value has no matching label in the data dictionary
     */
    public DFDModel createDataFlowDiagram(ContextDataFlowDiagram contextDFD) {
        Context context = contextDFD.getContexts().getFirst();
        DataDictionary dd = contextDFD.getDd();

        for (ContextApplication application : context.getContextDefinitions()) {
            if (!(application instanceof DFDNodeContextApplication nodeApplication)) {
                throw new UnsupportedOperationException("Only node context applications can be turned into labels: " + application);
            }
            Node node = nodeApplication.getNode();
            ContextType contextType = nodeApplication.getContextType();

            // add the label of every value of the context type that is bound to the node
            for (ContextValue contextValue : contextType.getContextValue()) {
                if (isBoundTo(contextValue, node)) {
                    addLabelIfMissing(node, findLabel(dd, contextType, contextValue));
                }
            }
        }

        return new DFDModel(contextDFD.getDfd(), dd);
    }

    private boolean isBoundTo(ContextValue contextValue, Node node) {
        ContextBinding binding = contextValue.getContextBinding();
        if (binding == null) {
            return false;
        }
        for (ContextBindingPredicate predicate : binding.getContextBindingPredicates()) {
            if (!(predicate instanceof NodeNameContextBindingPredicate nodeNamePredicate)) {
                throw new UnsupportedOperationException("Only node name predicates can be turned into labels: " + predicate);
            }
            if (nodeNamePredicate.getName().equals(node.getEntityName())) {
                return true;
            }
        }
        return false;
    }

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
        throw new IllegalStateException("The data dictionary has no label "
                + contextType.getName() + "." + contextValue.getName());
    }

    private void addLabelIfMissing(Node node, Label label) {
        // only add the label, if the node does not have it already
        if (!node.getProperties().contains(label)) {
            node.getProperties().add(label);
        }
    }
}
