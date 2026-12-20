package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.Behavior;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.datadictionary.Pin;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

/**
 * A label of a DFD element that should be moved into a context.
 * <p>
 * Each kind of DFD element has its own application. Currently, only {@link NodeContextLabelApplication} is turned
 * into context; {@link BehaviorContextLabelApplication} is a placeholder.
 */
public sealed interface ContextLabelApplication {

    Label label();

    /** Returns the name of the context type, which is the name of the label type, e.g. {@code Location}. */
    default String contextType() {
        return ((LabelType) label().eContainer()).getEntityName();
    }

    /** Returns the name of the context value, which is the name of the label, e.g. {@code nonEU}. */
    default String contextValue() {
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
     * <p>
     * Placeholder: it is not turned into context yet. Later it would become a {@code DFDDataContextApplication}.
     *
     * @param behavior the behavior that sets the label
     * @param pin      the output pin of the data
     * @param label    the label, which becomes a context value
     */
    record BehaviorContextLabelApplication(Behavior behavior, Pin pin, Label label)
            implements ContextLabelApplication {
    }
}
