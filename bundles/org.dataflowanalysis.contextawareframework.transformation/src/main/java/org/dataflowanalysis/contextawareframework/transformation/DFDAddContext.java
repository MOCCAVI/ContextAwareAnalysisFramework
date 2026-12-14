package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.*;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceImpl;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * This class provides functionality to add context to a DFD.
 */
public class DFDAddContext {
    /** File name of the data flow diagram written by {@link #save(ContextDataFlowDiagram, URI)}. */
    public static final String DATA_FLOW_DIAGRAM_FILE = "default.dataflowdiagram";
    /** File name of the data dictionary written by {@link #save(ContextDataFlowDiagram, URI)}. */
    public static final String DATA_DICTIONARY_FILE = "default.datadictionary";
    /** File name of the first context written by {@link #save(ContextDataFlowDiagram, URI)}. */
    public static final String CONTEXT_FILE = "default.context";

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
     * Saves a context DFD into a folder: the data flow diagram as {@value #DATA_FLOW_DIAGRAM_FILE}, the data
     * dictionary as {@value #DATA_DICTIONARY_FILE} and the first context as {@value #CONTEXT_FILE}. Further contexts
     * are saved as {@code default-1.context}, {@code default-2.context}, and so on.
     * <p>
     * The files reference each other with relative paths, so the folder can be moved as a whole.
     * <p>
     * Note: the data flow diagram, the data dictionary and the contexts are moved to the new files, so saving their
     * resources again writes into the given folder.
     *
     * @param contextDFD the context DFD to save
     * @param folder     the folder to save into, e.g. {@code URI.createFileURI("/path/to/OnlineShop")}
     * @throws IOException if a file cannot be written
     */
    public void save(ContextDataFlowDiagram contextDFD, URI folder) throws IOException {
        DataFlowDiagram dfd = contextDFD.getDfd();
        DataDictionary dd = contextDFD.getDd();

        // resolve all references first, otherwise they would still point to the files the model was loaded from
        EcoreUtil.resolveAll(dfd);
        EcoreUtil.resolveAll(dd);

        // keep new files in the resource set of the DFD, if it was loaded from a file
        ResourceSet resourceSet = Optional.ofNullable(dfd.eResource())
                .map(Resource::getResourceSet)
                .orElseGet(ResourceSetImpl::new);

        List<Resource> resources = new ArrayList<>();
        resources.add(moveToFile(dfd, folder.appendSegment(DATA_FLOW_DIAGRAM_FILE), resourceSet));
        resources.add(moveToFile(dd, folder.appendSegment(DATA_DICTIONARY_FILE), resourceSet));

        List<Context> contexts = contextDFD.getContexts();
        for (int i = 0; i < contexts.size(); i++) {
            String contextFile = i == 0 ? CONTEXT_FILE : "default-" + i + ".context";
            resources.add(moveToFile(contexts.get(i), folder.appendSegment(contextFile), resourceSet));
        }

        // save only after all files have their new location, so the references between them are relative
        for (Resource resource : resources) {
            resource.save(Map.of(XMLResource.OPTION_ENCODING, "UTF-8"));
        }
    }

    /**
     * Moves a model into a file: its resource gets the new location, or a new resource is created if the model is
     * not in a resource yet.
     *
     * @param root        the root object of the model
     * @param uri         the location of the file
     * @param resourceSet the resource set for a new resource
     * @return the resource of the model at the new location
     */
    private Resource moveToFile(EObject root, URI uri, ResourceSet resourceSet) {
        Resource resource = root.eResource();
        if (resource == null) {
            // e.g. a context or a model created in memory
            resource = new XMIResourceImpl(uri);
            resourceSet.getResources().add(resource);
            resource.getContents().add(root);
        } else {
            resource.setURI(uri);
        }
        return resource;
    }
}
