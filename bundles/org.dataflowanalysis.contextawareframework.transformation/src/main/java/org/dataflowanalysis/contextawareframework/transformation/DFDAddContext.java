package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.*;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;

import java.util.*;

public class DFDAddContext {
    private final ContextFactory contextFactory = ContextFactory.eINSTANCE;

    public Context convert(DataFlowDiagram dfd, DataDictionary dataDictionary, Set<String> contextLabelTypes, boolean removeFromNodes) {
        Context context = contextFactory.createContext();

        for (LabelType labelType : dataDictionary.getLabelTypes()) {
            if (!contextLabelTypes.contains(labelType.getEntityName())) {
                continue;
            }

            ContextType contextType = contextFactory.createContextType();
            contextType.setName(labelType.getEntityName());
            context.getContextTypes().add(contextType);

            Map<Label, ContextValue> valueByLabel = new LinkedHashMap<>();
            for (Label label : labelType.getLabel()) {
                ContextValue value = contextFactory.createContextValue();
                value.setName(label.getEntityName());
                contextType.getContextValue().add(value);
                valueByLabel.put(label, value);
            }

            Map<ContextValue, ContextBinding> bindingByValue = new LinkedHashMap<>();

            for (Node node : dfd.getNodes()) {
                List<Label> matching = new ArrayList<>(node.getProperties()
                        .stream()
                        .filter(valueByLabel::containsKey)
                        .toList());
                if (matching.isEmpty()) {
                    continue;
                }

                DFDNodeContextApplication application = contextFactory.createDFDNodeContextApplication();
                application.setContextType(contextType);
                application.setNode(node);
                context.getContextDefinitions().add(application);

                for (Label label : matching) {
                    ContextValue value = valueByLabel.get(label);
                    ContextBinding binding = bindingByValue.computeIfAbsent(value, v -> {
                        ContextBinding b = contextFactory.createContextBinding();
                        b.setContextValue(v);
                        context.getContextBindings().add(b);
                        return b;
                    });
                    NodeNameContextBindingPredicate predicate = contextFactory.createNodeNameContextBindingPredicate();
                    predicate.setName(node.getEntityName());
                    binding.getContextBindingPredicates().add(predicate);
                }

                if (removeFromNodes) {
                    node.getProperties().removeAll(matching);
                }
            }
        }
        return context;
    }
}