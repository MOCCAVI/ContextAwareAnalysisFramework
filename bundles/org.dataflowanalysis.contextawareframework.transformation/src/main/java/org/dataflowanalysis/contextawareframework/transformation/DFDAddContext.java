package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.*;
import org.dataflowanalysis.contextawareframework.transformation.label.AssignmentLabels;
import org.dataflowanalysis.contextawareframework.transformation.label.ContextLabelApplication;
import org.dataflowanalysis.contextawareframework.transformation.label.ContextLabelApplication.BehaviorContextLabelApplication;
import org.dataflowanalysis.contextawareframework.transformation.label.ContextLabelApplication.NodeContextLabelApplication;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

import java.util.List;

/**
 * This class provides functionality to add context to a DFD.
 */
public class DFDAddContext {
    private final ContextFactory contextFactory = ContextFactory.eINSTANCE;

    /**
     * Creates a context from the given label applications and removes those labels from their nodes and behaviors.
     * <p>
     * Note: the data flow diagram and data dictionary of the given {@code model} are modified in place.
     *
     * @param model        the data flow diagram and its data dictionary; the nodes and the assignments of the
     *                     behaviors lose the converted labels, the label types are left unchanged
     * @param applications the labels to turn into context
     * @return the model together with the created context
     */
    public ContextDataFlowDiagramUtil createContextDataFlowDiagram(DataFlowDiagramAndDictionary model, List<ContextLabelApplication> applications) {
        Context context = createContext(applications);
        removeContextLabels(applications);
        return new ContextDataFlowDiagramUtil(model, List.of(context));
    }

    /**
     * Creates a context from the given labels, without changing the DFD.
     * <p>
     * Node labels become node context applications, labels set by behaviors become data context applications. Each
     * output pin gets its own context types for its labels, because a binding can only select nodes, not pins.
     *
     * @param applications the labels to turn into context
     * @return the created context
     */
    public Context createContext(List<ContextLabelApplication> applications) {
        Context context = contextFactory.createContext();
        for (ContextLabelApplication application : applications) {
            switch (application) {
                case NodeContextLabelApplication nodeApplication -> addNodeContext(context, nodeApplication);
                case BehaviorContextLabelApplication behaviorApplication -> addBehaviorContext(context, behaviorApplication);
            }
        }

        return context;
    }

    /**
     * Removes the given labels from their DFD elements, i.e. from the nodes and from the assignments of the behaviors.
     *
     * @param applications the labels to remove
     */
    public void removeContextLabels(List<ContextLabelApplication> applications) {
        for (ContextLabelApplication application : applications) {
            switch (application) {
                case NodeContextLabelApplication nodeApplication ->
                        nodeApplication.node().getProperties().remove(nodeApplication.label());
                // the assignment stays, so that the pin keeps its other labels and the label can be restored
                case BehaviorContextLabelApplication behaviorApplication ->
                        AssignmentLabels.outputLabels(behaviorApplication.assignment()).remove(behaviorApplication.label());
            }
        }
    }

    // Adds the label of a node to the context
    private void addNodeContext(Context context, NodeContextLabelApplication application) {
        Node node = application.node();

        ContextType contextType = getOrCreateNodeContextType(context, application.contextTypeName());
        ContextValue contextValue = getOrCreateContextValue(contextType, application.contextValueName());

        // link a node to an active context type
        addNodeApplicationIfMissing(context, node, contextType);

        ContextBinding binding = getOrCreateBinding(context, contextValue);

        // link a node with a context value
        addNodePredicateIfMissing(binding, node);
    }

    // Adds the label that a behavior sets on the data of an output pin to the context
    private void addBehaviorContext(Context context, BehaviorContextLabelApplication application) {
        ContextType contextType = getOrCreateDataContextType(context, application);
        ContextValue contextValue = getOrCreateContextValue(contextType, application.contextValueName());

        // the value applies to the pin at every node with the behavior
        ContextBinding binding = getOrCreateBinding(context, contextValue);
        addNodePredicateIfMissing(binding, application.node());
    }

    // Returns the context type with the given name that is applied to nodes, and creates it if the context does not have it yet
    private ContextType getOrCreateNodeContextType(Context context, String typeName) {
        // only search the context types of nodes; context types of pins may have the same name
        return context.getContextDefinitions().stream()
                .filter(DFDNodeContextApplication.class::isInstance)
                .map(ContextApplication::getContextType)
                .filter(existingType -> existingType.getName().equals(typeName))
                .findFirst()
                .orElseGet(() -> createContextType(context, typeName));
    }

    // Returns the context type of the label type that is applied to the output pin of the behavior, and creates it together with its data context application if the context does not have it yet
    private ContextType getOrCreateDataContextType(Context context, BehaviorContextLabelApplication application) {
        return context.getContextDefinitions().stream()
                .filter(existingApplication -> existingApplication instanceof DFDDataContextApplication dataApplication
                        && dataApplication.getBehavior() == application.behavior()
                        && dataApplication.getPin() == application.pin())
                .map(ContextApplication::getContextType)
                .filter(existingType -> existingType.getName().equals(application.contextTypeName()))
                .findFirst()
                .orElseGet(() -> createDataContextType(context, application));
    }

    // Creates a context type for the label type of the application together with a data context application of its output pin
    private ContextType createDataContextType(Context context, BehaviorContextLabelApplication application) {
        // named after the label type like all context types, because the analysis finds the labels by that name
        ContextType contextType = createContextType(context, application.contextTypeName());

        DFDDataContextApplication dataApplication = contextFactory.createDFDDataContextApplication();
        dataApplication.setBehavior(application.behavior());
        dataApplication.setPin(application.pin());
        dataApplication.setContextType(contextType);
        context.getContextDefinitions().add(dataApplication);

        return contextType;
    }

    // Creates a context type with the given name in the context
    private ContextType createContextType(Context context, String typeName) {
        ContextType contextType = contextFactory.createContextType();
        contextType.setName(typeName);
        context.getContextTypes().add(contextType);

        return contextType;
    }

    // Returns the context value with the given name, and creates it if the context type does not have it yet
    private ContextValue getOrCreateContextValue(ContextType contextType, String valueName) {
        return contextType.getContextValue().stream()
                .filter(existingValue -> existingValue.getName().equals(valueName))
                .findFirst()
                .orElseGet(() -> createContextValue(contextType, valueName));
    }

    // Creates a context value with the given name in the context type
    private ContextValue createContextValue(ContextType contextType, String valueName) {
        ContextValue contextValue = contextFactory.createContextValue();
        contextValue.setName(valueName);
        contextType.getContextValue().add(contextValue);

        return contextValue;
    }

    // Adds a context application that applies the context type to the node, if the context does not have it yet
    private void addNodeApplicationIfMissing(Context context, Node node, ContextType contextType) {
        boolean applied = context.getContextDefinitions().stream()
                .anyMatch(existingApplication -> existingApplication instanceof DFDNodeContextApplication nodeApplication
                        && nodeApplication.getNode() == node && nodeApplication.getContextType() == contextType);
        if (applied) {
            return;
        }

        DFDNodeContextApplication application = contextFactory.createDFDNodeContextApplication();
        application.setNode(node);
        application.setContextType(contextType);
        context.getContextDefinitions().add(application);
    }

    // Adds a predicate that binds the node by its name, if the binding does not contain the node name yet
    private void addNodePredicateIfMissing(ContextBinding binding, Node node) {
        boolean bound = binding.getContextBindingPredicates().stream()
                .anyMatch(existingPredicate -> existingPredicate instanceof NodeNameContextBindingPredicate nodeNamePredicate
                        && nodeNamePredicate.getName().equals(node.getEntityName()));
        if (bound) {
            return;
        }

        NodeNameContextBindingPredicate predicate = contextFactory.createNodeNameContextBindingPredicate();
        predicate.setName(node.getEntityName());
        binding.getContextBindingPredicates().add(predicate);
    }

    // Returns the binding of the context value, and creates it if the value does not have one yet
    private ContextBinding getOrCreateBinding(Context context, ContextValue contextValue) {
        // only create ContextBinding, if not already created in context
        ContextBinding binding = contextValue.getContextBinding();
        if (binding == null) {
            binding = contextFactory.createContextBinding();
            binding.setContextValue(contextValue);
            context.getContextBindings().add(binding);
        }
        return binding;
    }
}
