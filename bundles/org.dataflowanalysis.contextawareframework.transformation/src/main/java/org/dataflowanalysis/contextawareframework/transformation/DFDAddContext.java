package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.*;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.xmi.XMLResource;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * This class provides functionality to add context to a DFD.
 */
public class DFDAddContext {
    private final ContextFactory contextFactory = ContextFactory.eINSTANCE;

    /**
     * Creates a context from the given label applications and removes those labels from their nodes.
     * <p>
     * Note: the data flow diagram of the given {@code model} is modified in place.
     *
     * @param model        the data flow diagram and its data dictionary; the nodes lose the converted labels,
     *                     the data dictionary is left unchanged
     * @param applications the labels to turn into context; currently only node labels are converted
     * @return the model together with the created context
     */
    public ContextDataFlowDiagram createContextDataFlowDiagram(DFDModel model, List<ContextLabelApplication> applications) {
        Context context = createContext(applications);
        removeContextLabels(applications);
        return new ContextDataFlowDiagram(model, List.of(context));
    }

    /**
     * Removes the given labels from their DFD elements.
     * <p>
     * Currently only node labels are removed; behavior and flow labels stay in the model.
     *
     * @param applications the labels to remove
     */
    public void removeContextLabels(List<ContextLabelApplication> applications) {
        for (ContextLabelApplication application : applications) {
            switch (application) {
                case NodeContextLabelApplication nodeApplication ->
                        nodeApplication.node().getProperties().remove(nodeApplication.label());
                // behavior and flow labels are not moved into the context yet
                case BehaviorContextLabelApplication behaviorApplication -> { }
                case FlowContextLabelApplication flowApplication -> { }
            }
        }
    }

    /**
     * Creates a context from the given labels, without changing the DFD.
     * <p>
     * Currently only node labels are turned into context; behavior and flow labels are skipped.
     *
     * @param applications the labels to turn into context
     * @return the created context
     */
    public Context createContext(List<ContextLabelApplication> applications) {
        Context context = contextFactory.createContext();
        for (ContextLabelApplication application : applications) {
            switch (application) {
                case NodeContextLabelApplication nodeApplication -> addNodeContext(context, nodeApplication);
                // behavior and flow labels are not turned into context yet
                case BehaviorContextLabelApplication behaviorApplication -> { }
                case FlowContextLabelApplication flowApplication -> { }
            }
        }

        return context;
    }

    /**
     * Adds the label of a node to the context.
     * <p>
     * The label type becomes a context type and the label a context value. The node gets a context application
     * for the context type, and the binding of the value lists the name of the node.
     *
     * @param context     the context to add to
     * @param application the node label to turn into context
     */
    private void addNodeContext(Context context, NodeContextLabelApplication application) {
        Node node = application.node();

        ContextType contextType = getOrCreateContextType(context, application.contextType());
        ContextValue contextValue = getOrCreateContextValue(contextType, application.contextValue());

        // link a node to an active context type
        addApplicationNodeIfMissing(context, node, contextType);

        ContextBinding binding = getOrCreateBinding(context, contextValue);

        // link a node with a context value
        addNodePredicateIfMissing(binding, node);
    }

    /**
     * Returns the context type with the given name, and creates it if the context does not have it yet.
     *
     * @param context  the context containing the context types
     * @param typeName the name of the context type
     * @return the existing or created context type
     */
    private ContextType getOrCreateContextType(Context context, String typeName) {
        // only create context type, if not already created
        ContextType contextType = null;
        for (ContextType existingType : context.getContextTypes()) {
            if (existingType.getName().equals(typeName)) {
                contextType = existingType;
                break;
            }
        }
        if (contextType == null) {
            contextType = contextFactory.createContextType();
            contextType.setName(typeName);
            context.getContextTypes().add(contextType);
        }
        return contextType;
    }

    /**
     * Returns the context value with the given name, and creates it if the context type does not have it yet.
     *
     * @param contextType the context type containing the values
     * @param valueName   the name of the context value
     * @return the existing or created context value
     */
    private ContextValue getOrCreateContextValue(ContextType contextType, String valueName) {
        // only create context value, if not already created
        ContextValue contextValue = null;
        for (ContextValue existingValue : contextType.getContextValue()) {
            if (existingValue.getName().equals(valueName)) {
                contextValue = existingValue;
                break;
            }
        }
        if (contextValue == null) {
            contextValue = contextFactory.createContextValue();
            contextValue.setName(valueName);
            contextType.getContextValue().add(contextValue);
        }
        return contextValue;
    }

    /**
     * Adds a context application that applies the context type to the node, if the context does not have it yet.
     *
     * @param context     the context containing the context definitions
     * @param node        the node the context type applies to
     * @param contextType the context type to apply
     */
    private void addApplicationNodeIfMissing(Context context, Node node, ContextType contextType) {
        // only create a ContextApplication, if not already created in context
        for (ContextApplication existingApplication : context.getContextDefinitions()) {
            if (existingApplication instanceof DFDNodeContextApplication nodeApplication) {
                if (nodeApplication.getNode() == node && nodeApplication.getContextType() == contextType) {
                    return;
                }
            }
        }
        DFDNodeContextApplication application = contextFactory.createDFDNodeContextApplication();
        application.setNode(node);
        application.setContextType(contextType);
        context.getContextDefinitions().add(application);
    }

    /**
     * Adds a predicate that binds the node by its name, if the binding does not contain the node name yet.
     *
     * @param binding the binding of a context value
     * @param node    the node to bind
     */
    private void addNodePredicateIfMissing(ContextBinding binding, Node node) {
        // only create predicate, if node is not in the binding
        for (ContextBindingPredicate p : binding.getContextBindingPredicates()) {
            if (p instanceof NodeNameContextBindingPredicate n
                    && n.getName().equals(node.getEntityName())) {
                return;
            }
        }
        NodeNameContextBindingPredicate predicate = contextFactory.createNodeNameContextBindingPredicate();
        predicate.setName(node.getEntityName());
        binding.getContextBindingPredicates().add(predicate);
    }

    /**
     * Returns the binding of the context value, and creates it if the value does not have one yet.
     *
     * @param context      the context containing the bindings
     * @param contextValue the context value to bind
     * @return the existing or created binding
     */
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

    /**
     * Saves the context as a file in the same folder as the data flow diagram.
     * <p>
     * The DFD must have been loaded from a resource, because the file location is taken from its resource.
     *
     * @param context         the context to save
     * @param dfd             the data flow diagram the context belongs to
     * @param contextFileName the file name of the context, e.g. {@code default.context}
     * @throws IOException if the file cannot be written
     */
    public void save(Context context, DataFlowDiagram dfd, String contextFileName) throws IOException {
        // the resource the DFD was loaded from
        Resource dfdResource = dfd.eResource();
        ResourceSet resourceSet = dfdResource.getResourceSet();

        URI contextUri = dfdResource.getURI()
                .trimSegments(1)
                .appendSegment(contextFileName);

        Resource contextResource = resourceSet.createResource(contextUri);
        contextResource.getContents().add(context);
        contextResource.save(Map.of(XMLResource.OPTION_ENCODING, "UTF-8"));
    }
}
