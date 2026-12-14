package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.dataflowdiagram.Flow;

/**
 * A label of a flow that should be moved into a context.
 * <p>
 * Placeholder: it is not turned into context yet. Later it would become a {@code DFDFlowContextApplication}.
 * Flows in a DFD have no labels themselves, so the label has to come from somewhere else.
 *
 * @param flow  the flow the label belongs to
 * @param label the label, which becomes a context value
 */
public record FlowContextLabelApplication(Flow flow, Label label) implements ContextLabelApplication {
}
