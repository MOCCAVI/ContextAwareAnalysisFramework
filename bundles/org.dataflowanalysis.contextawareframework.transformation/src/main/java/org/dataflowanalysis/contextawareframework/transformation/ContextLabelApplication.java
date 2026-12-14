package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;

/**
 * A label of a DFD element that should be moved into a context.
 * <p>
 * Each kind of DFD element has its own application. Currently, only {@link NodeContextLabelApplication} is turned
 * into context; {@link BehaviorContextLabelApplication} and {@link FlowContextLabelApplication} are placeholders.
 */
public sealed interface ContextLabelApplication
        permits NodeContextLabelApplication, BehaviorContextLabelApplication, FlowContextLabelApplication {

    /**
     * Returns the label that becomes a context value.
     *
     * @return the label
     */
    Label label();

    /**
     * Returns the name of the context type, which is the name of the label type.
     *
     * @return the name of the label type, e.g. {@code Location}
     */
    default String contextType() {
        return ((LabelType) label().eContainer()).getEntityName();
    }

    /**
     * Returns the name of the context value, which is the name of the label.
     *
     * @return the name of the label, e.g. {@code nonEU}
     */
    default String contextValue() {
        return label().getEntityName();
    }
}
