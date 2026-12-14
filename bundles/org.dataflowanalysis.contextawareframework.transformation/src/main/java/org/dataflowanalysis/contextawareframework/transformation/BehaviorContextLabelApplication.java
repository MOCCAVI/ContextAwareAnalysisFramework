package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.Behavior;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.Pin;

/**
 * A label that a behavior sets on the data leaving one of its pins, which should be moved into a context.
 * <p>
 * Placeholder: it is not turned into context yet. Later it would become a {@code DFDDataContextApplication}.
 *
 * @param behavior the behavior that sets the label
 * @param pin      the output pin of the data
 * @param label    the label, which becomes a context value
 */
public record BehaviorContextLabelApplication(Behavior behavior, Pin pin, Label label)
        implements ContextLabelApplication {
}
