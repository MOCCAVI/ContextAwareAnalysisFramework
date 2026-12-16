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

    Label label();


    default String contextType() {
        return ((LabelType) label().eContainer()).getEntityName();
    }


    default String contextValue() {
        return label().getEntityName();
    }
}
