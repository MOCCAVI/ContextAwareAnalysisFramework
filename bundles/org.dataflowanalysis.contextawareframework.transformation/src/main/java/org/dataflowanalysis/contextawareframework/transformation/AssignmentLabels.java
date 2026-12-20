package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.AbstractAssignment;
import org.dataflowanalysis.dfd.datadictionary.Assignment;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.SetAssignment;
import org.dataflowanalysis.dfd.datadictionary.TRUE;
import org.dataflowanalysis.dfd.datadictionary.UnsetAssignment;

import java.util.List;

/**
 * Reads the labels that the assignments of a behavior set or unset on the data of their output pins.
 */
public final class AssignmentLabels {

    private AssignmentLabels() {
    }

    /**
     * Checks whether the assignment sets its labels independent of the incoming data, which is the case for a
     * {@link SetAssignment} and for an {@link Assignment} with the term {@link TRUE}.
     *
     * @param assignment the assignment to check
     * @return {@code true} if the assignment always sets its labels
     */
    public static boolean isUnconditional(AbstractAssignment assignment) {
        return assignment instanceof SetAssignment
                || assignment instanceof Assignment assignmentWithTerm && assignmentWithTerm.getTerm() instanceof TRUE;
    }

    /**
     * Returns the labels that the assignment sets or unsets. The list is the one of the assignment, so changes to it
     * change the assignment.
     *
     * @param assignment the assignment
     * @return the output labels, or an empty list for a forwarding assignment
     */
    public static List<Label> outputLabels(AbstractAssignment assignment) {
        return switch (assignment) {
            case Assignment assignmentWithTerm -> assignmentWithTerm.getOutputLabels();
            case SetAssignment setAssignment -> setAssignment.getOutputLabels();
            case UnsetAssignment unsetAssignment -> unsetAssignment.getOutputLabels();
            default -> List.of();
        };
    }

    /**
     * Checks whether an assignment after the given one may remove the label from the same output pin again. An
     * {@link UnsetAssignment} always removes its labels, an {@link Assignment} whose term is not {@link TRUE} removes
     * them whenever its term is false.
     *
     * @param assignments the assignments of a behavior, in the order of their evaluation
     * @param index       the index of the assignment that sets the label
     * @param label       the label
     * @return {@code true} if a later assignment of the output pin may remove the label
     */
    public static boolean isRemovedLater(List<AbstractAssignment> assignments, int index, Label label) {
        AbstractAssignment assignment = assignments.get(index);
        for (AbstractAssignment laterAssignment : assignments.subList(index + 1, assignments.size())) {
            boolean mayRemove = laterAssignment instanceof UnsetAssignment
                    || laterAssignment instanceof Assignment && !AssignmentLabels.isUnconditional(laterAssignment);
            if (mayRemove && laterAssignment.getOutputPin() == assignment.getOutputPin()
                    && AssignmentLabels.outputLabels(laterAssignment).contains(label)) {
                return true;
            }
        }
        return false;
    }
}
