package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.*;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.xmi.XMLResource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DFDAddContext {
    private final ContextFactory contextFactory = ContextFactory.eINSTANCE;

    public Context convert(DataFlowDiagram dfd, DataDictionary dd) {
        List<NodeContextAssignment> assignments = identifyLabels(dfd, dd);

        Context context = contextFactory.createContext();
        for (NodeContextAssignment assignment : assignments) {
            Node node = assignment.node();

            ContextType contextType = getOrCreateContextType(context, assignment.contextType());
            ContextValue contextValue = getOrCreateContextValue(contextType, assignment.contextValue());

            // link a node to an active context type
            addApplicationNodeIfMissing(context, node, contextType);

            ContextBinding binding = getOrCreateBinding(context, contextValue);

            // link a node with a context value
            addNodePredicateIfMissing(binding, node);
        }

        return context;
    }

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


    private List<NodeContextAssignment> identifyLabels(DataFlowDiagram dfd, DataDictionary dataDictionary) {
        // some magic to identify the labels
        List<NodeContextAssignment> assignments = new ArrayList<>();

        // temporarily put ALL labels in the list
        List<Node> dfdNodes = dfd.getNodes();
        for (Node node : dfdNodes) {
            for (Label label : node.getProperties()) {
                LabelType type = (LabelType) label.eContainer();
                NodeContextAssignment assignment = new NodeContextAssignment(node, type.getEntityName(), label.getEntityName());
                assignments.add(assignment);
            }
        }
        return assignments;
    }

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