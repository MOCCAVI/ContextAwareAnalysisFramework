package org.dataflowanalysis.contextawareframework.transformation.label;

import org.dataflowanalysis.dfd.datadictionary.AbstractAssignment;
import org.dataflowanalysis.dfd.datadictionary.Behavior;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.datadictionary.Pin;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

/**
 * A label of a DFD element that should be moved into a context.
 * <p>
 * Each kind of DFD element has its own application: {@link NodeContextLabelApplication} for the labels of nodes and
 * {@link BehaviorContextLabelApplication} for the labels that behaviors set on data.
 */
public sealed interface ContextLabelApplication {

    Label label();

    /** Returns the name of the context type, which is the name of the label type, e.g. {@code Location}. */
    default String contextTypeName() {
        return ((LabelType) label().eContainer()).getEntityName();
    }

    /** Returns the name of the context value, which is the name of the label, e.g. {@code nonEU}. */
    default String contextValueName() {
        return label().getEntityName();
    }

    /**
     * A label of a node that should be moved into a context.
     *
     * @param node  the node that has the label
     * @param label the label, which becomes a context value
     */
    record NodeContextLabelApplication(Node node, Label label) implements ContextLabelApplication {
    }

    /**
     * A label that a behavior sets on the data leaving one of its pins, which should be moved into a context.
     * It becomes a {@code DFDDataContextApplication} of the behavior and the pin.
     *
     * @param node       the node that has the behavior, which the context value is bound to
     * @param assignment the assignment of the behavior that sets the label
     * @param label      the label, which becomes a context value
     */
    record BehaviorContextLabelApplication(Node node, AbstractAssignment assignment, Label label)
            implements ContextLabelApplication {

        /** Returns the behavior that sets the label, which is the behavior of the node. */
        public Behavior behavior() {
            return node.getBehavior();
        }

        /** Returns the output pin of the data that gets the label. */
        public Pin pin() {
            return assignment.getOutputPin();
        }
    }
}
