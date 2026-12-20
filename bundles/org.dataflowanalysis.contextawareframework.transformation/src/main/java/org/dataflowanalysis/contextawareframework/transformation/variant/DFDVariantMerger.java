package org.dataflowanalysis.contextawareframework.transformation.variant;

import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextApplication;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDDataContextApplication;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDNodeContextApplication;
import org.dataflowanalysis.contextawareframework.transformation.ContextDataFlowDiagramUtil;
import org.dataflowanalysis.contextawareframework.transformation.DFDAddContext;
import org.dataflowanalysis.contextawareframework.transformation.label.AssignmentLabels;
import org.dataflowanalysis.contextawareframework.transformation.label.ContextLabelApplication;
import org.dataflowanalysis.contextawareframework.transformation.label.ContextLabelFinder;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.dfd.datadictionary.AbstractAssignment;
import org.dataflowanalysis.dfd.datadictionary.Assignment;
import org.dataflowanalysis.dfd.datadictionary.Behavior;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.ForwardingAssignment;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelReference;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.datadictionary.Pin;
import org.dataflowanalysis.dfd.datadictionary.Term;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryFactory;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Flow;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Merges variants of a DFD into one context DFD with one context per variant.
 * <p>
 * Variants can be merged if they have the same {@link Structure} and only differ in the labels that the
 * transformation moves into the context, i.e. node labels and labels that behaviors always set. The elements of
 * different variants are matched by name, because their IDs may differ: nodes by their names, output pins by the
 * flows that start at them.
 */
public class DFDVariantMerger {

    /**
     * The structure of a data flow diagram, described by names.
     *
     * @param nodes the nodes with their types, e.g. {@code Process config_service}
     * @param flows the flows with their source and destination nodes, e.g.
     *              {@code config_service -> discovery_service: config_service}
     */
    public record Structure(Set<String> nodes, Set<String> flows) {
    }

    /**
     * Describes the structure of a data flow diagram.
     *
     * @param dfd the data flow diagram
     * @return its structure; variants with equal structures can be merged
     */
    public Structure structureOf(DataFlowDiagram dfd) {
        Set<String> nodes = dfd.getNodes().stream()
                .map(node -> node.eClass().getName() + " " + node.getEntityName())
                .collect(Collectors.toSet());
        return new Structure(nodes, new TreeSet<>(describeFlows(dfd).values()));
    }

    /**
     * Transforms the variants together with the labels of their behaviors and merges them into one context DFD.
     * Its model is the model of the first variant, extended by the label types of all variants, and it has one
     * context per variant, in the given order.
     * <p>
     * Note: all variants are modified in place.
     *
     * @param variants the variants to merge, at least one
     * @return the model of the first variant with the contexts of all variants
     * @throws IllegalArgumentException if a variant has another structure than the first one, if it keeps other
     *                                  labels in its behaviors, or if it sets a label on a pin without flows
     */
    public ContextDataFlowDiagramUtil merge(List<DataFlowDiagramAndDictionary> variants) {
        if (variants.isEmpty()) {
            throw new IllegalArgumentException("At least one variant is needed");
        }

        DataFlowDiagramAndDictionary shared = variants.getFirst();
        Structure sharedStructure = structureOf(shared.dataFlowDiagram());
        List<Context> contexts = new ArrayList<>();
        contexts.add(transform(shared));
        Map<String, List<String>> sharedBehaviors = describeBehaviors(shared.dataFlowDiagram());

        for (int i = 1; i < variants.size(); i++) {
            DataFlowDiagramAndDictionary variant = variants.get(i);
            if (!structureOf(variant.dataFlowDiagram()).equals(sharedStructure)) {
                throw new IllegalArgumentException("Variant " + i + " has another structure than the first variant");
            }

            Context context = transform(variant);

            // the labels that stay in the model are shared by all contexts, so they must be the same
            if (!describeBehaviors(variant.dataFlowDiagram()).equals(sharedBehaviors)) {
                throw new IllegalArgumentException(
                        "Variant " + i + " keeps other labels in its behaviors than the first variant");
            }

            addMissingLabels(variant.dataDictionary(), shared.dataDictionary());
            applyToSharedModel(context, variant.dataFlowDiagram(), shared.dataFlowDiagram(), i);
            contexts.add(context);
        }

        return new ContextDataFlowDiagramUtil(shared, contexts);
    }

    // Moves the node labels and the labels that the behaviors always set into a new context
    private Context transform(DataFlowDiagramAndDictionary variant) {
        List<ContextLabelApplication> applications = new ContextLabelFinder().findContextLabelApplications(variant, true);
        return new DFDAddContext().createContextDataFlowDiagram(variant, applications).getContexts().getFirst();
    }

    // Lets the context of a variant apply to the elements of the shared model instead of its own; the bindings select nodes by name and need no change
    private void applyToSharedModel(Context context, DataFlowDiagram variant, DataFlowDiagram shared, int index) {
        Map<String, Node> sharedNodes = shared.getNodes().stream()
                .collect(Collectors.toMap(Node::getEntityName, Function.identity()));
        Map<Pin, Pin> sharedPins = matchOutputPins(variant, shared);

        for (ContextApplication application : context.getContextDefinitions()) {
            switch (application) {
                case DFDNodeContextApplication nodeApplication ->
                        nodeApplication.setNode(sharedNodes.get(nodeApplication.getNode().getEntityName()));
                case DFDDataContextApplication dataApplication -> {
                    Pin sharedPin = sharedPins.get(dataApplication.getPin());
                    if (sharedPin == null) {
                        throw new IllegalArgumentException("Variant " + index
                                + " sets a label on an output pin without flows, which cannot be matched");
                    }
                    dataApplication.setPin(sharedPin);
                    dataApplication.setBehavior((Behavior) sharedPin.eContainer());
                }
                default -> throw new UnsupportedOperationException("No such context application supported: " + application);
            }
        }
    }

    // Matches each output pin of the variant with the output pin of the shared model where the same flows start
    private Map<Pin, Pin> matchOutputPins(DataFlowDiagram variant, DataFlowDiagram shared) {
        Map<String, Pin> sharedSourcePins = new HashMap<>();
        describeFlows(shared).forEach((flow, description) -> sharedSourcePins.put(description, flow.getSourcePin()));

        Map<Pin, Pin> pins = new HashMap<>();
        describeFlows(variant).forEach((flow, description) -> {
            Pin sharedPin = sharedSourcePins.get(description);
            Pin matchedPin = pins.putIfAbsent(flow.getSourcePin(), sharedPin);
            if (matchedPin != null && matchedPin != sharedPin) {
                throw new IllegalArgumentException("The flows of an output pin start at different pins in the first variant");
            }
        });
        return pins;
    }

    // Adds the label types and labels of the variant that the shared data dictionary does not have yet, matched by name; their IDs are derived from their names, so that merging the same variants again gives the same files
    private void addMissingLabels(DataDictionary variant, DataDictionary shared) {
        for (LabelType labelType : variant.getLabelTypes()) {
            LabelType sharedType = shared.getLabelTypes().stream()
                    .filter(existingType -> existingType.getEntityName().equals(labelType.getEntityName()))
                    .findFirst()
                    .orElseGet(() -> {
                        LabelType createdType = datadictionaryFactory.eINSTANCE.createLabelType();
                        createdType.setId(DFDVariantMerger.idFromName(labelType.getEntityName()));
                        createdType.setEntityName(labelType.getEntityName());
                        shared.getLabelTypes().add(createdType);
                        return createdType;
                    });

            for (Label label : labelType.getLabel()) {
                if (sharedType.getLabel().stream().noneMatch(existing -> existing.getEntityName().equals(label.getEntityName()))) {
                    Label createdLabel = datadictionaryFactory.eINSTANCE.createLabel();
                    createdLabel.setId(DFDVariantMerger.idFromName(labelType.getEntityName() + "." + label.getEntityName()));
                    createdLabel.setEntityName(label.getEntityName());
                    sharedType.getLabel().add(createdLabel);
                }
            }
        }
    }

    // Derives an ID from a name, without the spaces that a list of references in a file cannot contain
    private static String idFromName(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)).toString();
    }

    // Describes each flow by its source node, destination node and name; parallel flows with the same description are numbered in their order
    private Map<Flow, String> describeFlows(DataFlowDiagram dfd) {
        Map<Flow, String> descriptions = new LinkedHashMap<>();
        Map<String, Integer> occurrences = new HashMap<>();
        for (Flow flow : dfd.getFlows()) {
            String description = flow.getSourceNode().getEntityName() + " -> " + flow.getDestinationNode().getEntityName()
                    + ": " + flow.getEntityName();
            int occurrence = occurrences.merge(description, 1, Integer::sum);
            descriptions.put(flow, occurrence == 1 ? description : description + " #" + occurrence);
        }
        return descriptions;
    }

    // Describes for each node what its behavior does with the labels that stay in it, by names, so that variants can be compared
    private Map<String, List<String>> describeBehaviors(DataFlowDiagram dfd) {
        Map<Pin, Set<String>> flowsByPin = new HashMap<>();
        describeFlows(dfd).forEach((flow, description) -> {
            flowsByPin.computeIfAbsent(flow.getSourcePin(), pin -> new TreeSet<>()).add(description);
            flowsByPin.computeIfAbsent(flow.getDestinationPin(), pin -> new TreeSet<>()).add(description);
        });

        Map<String, List<String>> behaviors = new HashMap<>();
        for (Node node : dfd.getNodes()) {
            List<String> assignments = node.getBehavior() == null ? List.of() : node.getBehavior().getAssignment().stream()
                    .map(assignment -> describe(assignment, flowsByPin))
                    .toList();
            behaviors.put(node.getEntityName(), assignments);
        }
        return behaviors;
    }

    // Describes an assignment by its kind, term, the flows of its pins and its labels
    private String describe(AbstractAssignment assignment, Map<Pin, Set<String>> flowsByPin) {
        List<Pin> inputPins = switch (assignment) {
            case Assignment assignmentWithTerm -> assignmentWithTerm.getInputPins();
            case ForwardingAssignment forwardingAssignment -> forwardingAssignment.getInputPins();
            default -> List.of();
        };
        String term = assignment instanceof Assignment assignmentWithTerm ? " " + describe(assignmentWithTerm.getTerm()) : "";
        return assignment.eClass().getName() + term
                + " from " + inputPins.stream().map(pin -> flowsByPin.getOrDefault(pin, Set.of())).toList()
                + " to " + flowsByPin.getOrDefault(assignment.getOutputPin(), Set.of())
                + " labels " + AssignmentLabels.outputLabels(assignment).stream().map(this::describe).sorted().toList();
    }

    // Describes a term with its sub terms and referenced labels, e.g. AND[LabelReference Level.High[], TRUE[]]
    private String describe(Term term) {
        if (term == null) {
            return "null";
        }
        String label = term instanceof LabelReference reference ? " " + describe(reference.getLabel()) : "";
        return term.eClass().getName() + label + term.eContents().stream().map(child -> describe((Term) child)).toList();
    }

    // Describes a label by its type and name, e.g. Level.High
    private String describe(Label label) {
        return ((LabelType) label.eContainer()).getEntityName() + "." + label.getEntityName();
    }
}
