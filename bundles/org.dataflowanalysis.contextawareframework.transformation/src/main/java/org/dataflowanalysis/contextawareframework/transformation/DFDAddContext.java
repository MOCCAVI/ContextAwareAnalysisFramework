package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.*;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DFDAddContext {
    private final ContextFactory contextFactory = ContextFactory.eINSTANCE;

    public Context convert(DataFlowDiagram dfd, DataDictionary dd) {
        Set<NodeContextAssignment> assignments = identifyLabels(dfd, dd);

        Context context = contextFactory.createContext();
        for (NodeContextAssignment assignment : assignments) {
            Node node = assignment.node();

            ContextType contextType = getOrCreateContextType(context, assignment.contextType());
            ContextValue contextValue = getOrCreateContextValue(contextType, assignment.contextValue());

            // Node mit Kontexttyp speichern (Application)
            addApplicationNodeIfMissing(context, node, contextType);

            // Value mit Anwendung speichern
            ContextBinding binding = getOrCreateBinding(context, contextValue);

            // Anwendung als Node
            addPredicateIfMissing(binding, node);
        }

        return context;
    }

    private Set<NodeContextAssignment> identifyLabels(DataFlowDiagram dfd, DataDictionary dataDictionary) {
        // some magic to identify the labels
        Set<NodeContextAssignment> assignments = new HashSet<>();

        // temporarily put all labels in the set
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
        // Typ erstellen, aber nur wenn es im Kontext noch nicht existiert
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
        // Value erstellen, aber nur wenn es im Kontexttyp noch nicht existiert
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
        // ContextApplication nur erstellen, wenn es nicht schon in Context vorhanden ist
        for (ContextApplication existingApplication : context.getContextDefinitions()) {
            if (existingApplication instanceof DFDNodeContextApplication nodeApplication) {
                if (nodeApplication.getNode() == node && nodeApplication.getContextType() == contextType) {
                    return;
                }
            }
        }

        // Neue ContextApplication erstellen, wenn fehlt
        DFDNodeContextApplication application = contextFactory.createDFDNodeContextApplication();
        application.setNode(node);
        application.setContextType(contextType);
        context.getContextDefinitions().add(application);
    }

    private void addPredicateIfMissing(ContextBinding binding, Node node) {
        // Prädikat nur erstellen, wenn der Knoten im Binding noch nicht vorkommt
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
        // Contextbinding nur erstellen, wenn der nicht schon existiert
        ContextBinding binding = contextValue.getContextBinding();

        // Wenn kein ContextBinding vorhanden, Neues erstellen
        if (binding == null) {
            binding = contextFactory.createContextBinding();
            binding.setContextValue(contextValue);
            context.getContextBindings().add(binding);
        }

        return binding;
    }
}