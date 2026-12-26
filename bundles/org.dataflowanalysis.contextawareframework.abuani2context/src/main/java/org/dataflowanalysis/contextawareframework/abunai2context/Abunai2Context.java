package org.dataflowanalysis.contextawareframework.abunai2context;

import dev.abunai.confidentiality.analysis.model.uncertainty.UncertaintyPackage;
import dev.abunai.confidentiality.analysis.model.uncertainty.UncertaintySource;
import dev.abunai.confidentiality.analysis.model.uncertainty.UncertaintySourceCollection;
import dev.abunai.confidentiality.analysis.model.uncertainty.dfd.DFDBehaviorUncertaintyScenario;
import dev.abunai.confidentiality.analysis.model.uncertainty.dfd.DFDBehaviorUncertaintySource;
import dev.abunai.confidentiality.analysis.model.uncertainty.dfd.DFDComponentUncertaintyScenario;
import dev.abunai.confidentiality.analysis.model.uncertainty.dfd.DFDComponentUncertaintySource;
import dev.abunai.confidentiality.analysis.model.uncertainty.dfd.DFDConnectorUncertaintyScenario;
import dev.abunai.confidentiality.analysis.model.uncertainty.dfd.DFDConnectorUncertaintySource;
import dev.abunai.confidentiality.analysis.model.uncertainty.dfd.DFDExternalUncertaintyScenario;
import dev.abunai.confidentiality.analysis.model.uncertainty.dfd.DFDExternalUncertaintySource;
import dev.abunai.confidentiality.analysis.model.uncertainty.dfd.DFDInterfaceUncertaintyScenario;
import dev.abunai.confidentiality.analysis.model.uncertainty.dfd.DFDInterfaceUncertaintySource;
import dev.abunai.confidentiality.analysis.model.uncertainty.dfd.DFDUncertaintySource;
import org.apache.log4j.Logger;
import org.dataflowanalysis.analysis.dfd.DFDConfidentialityAnalysis;
import org.dataflowanalysis.analysis.utils.LoggerManager;
import org.dataflowanalysis.analysis.utils.ResourceUtils;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysis;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysisBuilder;
import org.dataflowanalysis.contextawareframework.analysis.resource.URIContextAwareResourceProvider;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextBinding;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextPackage;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextType;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextValue;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDBehaviorContextApplication;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDFlowContextApplication;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDNodeContextApplication;
import org.dataflowanalysis.dfd.datadictionary.AbstractAssignment;
import org.dataflowanalysis.dfd.datadictionary.Assignment;
import org.dataflowanalysis.dfd.datadictionary.Behavior;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.ForwardingAssignment;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.datadictionary.Pin;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryFactory;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryPackage;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.Flow;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;
import org.dataflowanalysis.dfd.dataflowdiagram.dataflowdiagramPackage;
import org.eclipse.core.runtime.Plugin;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.plugin.EcorePlugin;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import tools.mdsd.library.standalone.initialization.StandaloneInitializationException;
import tools.mdsd.library.standalone.initialization.StandaloneInitializerBuilder;
import tools.mdsd.modelingfoundations.identifier.Entity;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public class Abunai2Context {
    private static final String DEFAULT_ASSIGNMENT_STATE_NAME = "default";
    private static final String DEFAULT_ENTITY_NAME = "aName";

    private Logger logger = LoggerManager.getLogger(Abunai2Context.class);
    private ResourceSet resources = new ResourceSetImpl();

    public ContextAwareDataFlowAnalysis buildDataFlowAnalysis(Class<? extends Plugin> pluginActivator, String modelProjectName,
            String originalDataFlowDiagramPath, String originalDataDictionaryPath, String uncertaintyModel) {
        setupResources(pluginActivator, modelProjectName);
        UncertaintySourceCollection uncertaintySources = (UncertaintySourceCollection) this.loadModelContent(ResourceUtils.createRelativePluginURI(uncertaintyModel, modelProjectName));

        Path outputDirectory = Paths.get("target", "generated-models", modelProjectName).toAbsolutePath();

        URI dataFlowDiagramURI = createOutputURI(outputDirectory, originalDataFlowDiagramPath, "generated.dataflowdiagram");
        Resource dataFlowDiagramResource = resources.createResource(dataFlowDiagramURI);
        DataFlowDiagram dataFlowDiagram = (DataFlowDiagram) this.loadModelContent(ResourceUtils.createRelativePluginURI(originalDataFlowDiagramPath, modelProjectName));

        URI dataDictionaryURI = createOutputURI(outputDirectory, originalDataDictionaryPath, "generated.datadictionary");
        Resource dataDictionaryResource = resources.createResource(dataDictionaryURI);
        DataDictionary dataDictionary = (DataDictionary) this.loadModelContent(ResourceUtils.createRelativePluginURI(originalDataDictionaryPath, modelProjectName));

        URI contextURI = createOutputURI(outputDirectory, uncertaintyModel, "generated.context");
        Resource contextResource = resources.createResource(contextURI);
        Context context = ContextFactory.eINSTANCE.createContext();

        // Ensure that all cross-resource references are resolved before the transformation,
        // as some transformations compare referenced elements (e.g., assignments).
        EcoreUtil.resolveAll(this.resources);

        transform(dataFlowDiagram, dataDictionary, uncertaintySources, context);

        dataFlowDiagramResource.getContents().add(dataFlowDiagram);
        dataDictionaryResource.getContents().add(dataDictionary);
        contextResource.getContents().add(context);

        try {
            dataFlowDiagramResource.save(Map.of());
            dataDictionaryResource.save(Map.of());
            contextResource.save(Map.of());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        return new ContextAwareDataFlowAnalysisBuilder().standalone()
                .usePluginActivator(pluginActivator)
                .modelProjectName(modelProjectName)
                .useCustomResourceProvider(new URIContextAwareResourceProvider(dataFlowDiagramURI, dataDictionaryURI, contextURI))
                .build();
    }

    private URI createOutputURI(Path outputDirectory, String originalModelPath, String fileName) {
        Path relativeDirectory = Paths.get(originalModelPath).getParent();
        Path directory = relativeDirectory == null ? outputDirectory : outputDirectory.resolve(relativeDirectory);
        return URI.createFileURI(directory.resolve(fileName).toString());
    }

    private void transform(DataFlowDiagram dataFlowDiagram, DataDictionary dataDictionary, UncertaintySourceCollection uncertaintySources, Context context) {
        for (UncertaintySource uncertaintySource : uncertaintySources.getSources()) {
            if (!(uncertaintySource instanceof DFDUncertaintySource dfdUncertaintySource)) {
                this.logger.warn(String.format("Skipping uncertainty source '%s': Only DFD uncertainty sources are supported", uncertaintySource));
                continue;
            }
            switch (dfdUncertaintySource) {
                case DFDBehaviorUncertaintySource behaviorUncertaintySource -> transformBehaviorUncertainty(behaviorUncertaintySource, dataFlowDiagram, dataDictionary, context);
                case DFDComponentUncertaintySource componentUncertaintySource -> transformComponentUncertainty(componentUncertaintySource, dataFlowDiagram, context);
                case DFDConnectorUncertaintySource connectorUncertaintySource -> transformConnectorUncertainty(connectorUncertaintySource, dataDictionary, context);
                case DFDExternalUncertaintySource externalUncertaintySource -> transformExternalUncertainty(externalUncertaintySource, dataFlowDiagram, context);
                case DFDInterfaceUncertaintySource interfaceUncertaintySource -> transformInterfaceUncertainty(interfaceUncertaintySource, context);
                default -> throw new IllegalArgumentException("Unknown uncertainty source!");
            }
        }
    }

    /**
     * Transforms a behavior uncertainty into behavior context applications on the nodes referencing the uncertain behavior.
     * <p/>
     * The targeted behavior's assignments may be replaced by the assignments of each uncertainty scenario, which
     * changes the data produced by the behavior. For each scenario, a replacing behavior is created that contains
     * the targeted behavior's assignments (minus the uncertain ones) plus the scenario's assignments, and a behavior
     * context application is created for each node referencing the targeted behavior. The context type is named after
     * the targeted behavior and contains one context value for the current assignment state and one context value per
     * scenario, such that the analysis explores all possible assignment states: if a scenario's context value is
     * present, the replacing behavior is added to the node instead of the current assignment state.
     * @param behaviorUncertaintySource Behavior uncertainty to transform
     * @param dataFlowDiagram Data flow diagram containing the nodes referencing the targeted behavior
     * @param dataDictionary Data dictionary to add the replacing behaviors to
     * @param context Context to add the transformed uncertainty to
     */
    private void transformBehaviorUncertainty(DFDBehaviorUncertaintySource behaviorUncertaintySource, DataFlowDiagram dataFlowDiagram, DataDictionary dataDictionary, Context context) {
        Behavior behavior = behaviorUncertaintySource.getTarget();
        List<Node> targetedNodes = dataFlowDiagram.getNodes()
                .stream()
                .filter(node -> behavior.equals(node.getBehavior()))
                .toList();
        if (targetedNodes.isEmpty()) {
            this.logger.warn(String.format("Skipping behavior uncertainty '%s': No node references the targeted behavior '%s'", behaviorUncertaintySource, getEntityName(behavior)));
            return;
        }

        List<AbstractAssignment> currentAssignments = behaviorUncertaintySource.getTargetAssignments();
        ContextType contextType = getOrCreateContextType(context, getEntityName(behavior));
        createExploredContextValue(context, contextType, getAssignmentStateName(currentAssignments, DEFAULT_ASSIGNMENT_STATE_NAME));
        List<DFDBehaviorUncertaintyScenario> scenarios = behaviorUncertaintySource.getScenarios();
        for (int i = 0; i < scenarios.size(); i++) {
            DFDBehaviorUncertaintyScenario scenario = scenarios.get(i);
            ContextValue scenarioValue = createExploredContextValue(context, contextType, getAssignmentStateName(scenario.getTargetAssignments(), "scenario" + (i + 1)));
            Behavior replacingBehavior = createReplacingBehavior(behavior, currentAssignments, scenario.getTargetAssignments(), dataDictionary);
            for (Node node : targetedNodes) {
                createBehaviorContextApplication(context, node, replacingBehavior, scenarioValue, contextType);
            }
        }
    }

    /**
     * Transforms a component uncertainty into a node context application on the targeted node.
     * <p/>
     * The targeted node may be replaced by the target node of each uncertainty scenario, which changes the
     * node's properties. The context type is named after the label type of the targeted node's first property
     * and contains one context value for the current (first) property and one context value per scenario
     * node's first property. The current property is removed from the node such that it is provided by the
     * context instead, analogously to the external uncertainty transformation.
     * @param componentUncertaintySource Component uncertainty to transform
     * @param dataFlowDiagram Data flow diagram containing the targeted node
     * @param context Context to add the transformed uncertainty to
     */
    private void transformComponentUncertainty(DFDComponentUncertaintySource componentUncertaintySource, DataFlowDiagram dataFlowDiagram, Context context) {
        Node node = componentUncertaintySource.getTarget();
        List<Label> label = node.getProperties();
        if (label.isEmpty()) {
            this.logger.warn(String.format("Skipping component uncertainty '%s': The targeted node does not have any properties", componentUncertaintySource));
            return;
        }
        LabelType labelType = (LabelType) label.getFirst().eContainer();
        // TODO: Modularize to multiple labels

        ContextType contextType = getOrCreateContextType(context, getEntityName(labelType));
        String defaultPropertyName = getEntityName(label.getFirst());

        Node modifiedNode = dataFlowDiagram.getNodes().stream().filter(it -> it.equals(node)).findAny().orElseThrow();
        modifiedNode.getProperties().remove(label.getFirst());

        // Default
        createExploredContextValue(context, contextType, defaultPropertyName);

        for (DFDComponentUncertaintyScenario scenario : componentUncertaintySource.getScenarios()) {
            List<Label> replacingLabel = scenario.getTarget().getProperties();
            if (replacingLabel.isEmpty()) {
                this.logger.warn(String.format("Skipping scenario of component uncertainty '%s': The scenario node does not replace any properties", componentUncertaintySource));
                continue;
            }
            createExploredContextValue(context, contextType, getEntityName(replacingLabel.getFirst()));
        }

        DFDNodeContextApplication contextApplication = ContextFactory.eINSTANCE.createDFDNodeContextApplication();
        contextApplication.setNode(node);
        contextApplication.setContextType(contextType);
        context.getContextDefinitions().add(contextApplication);
    }

    /**
     * Transforms a connector uncertainty into flow context applications on the targeted flow and, if the assignments
     * are replaced, behavior context applications on the flow's source node.
     * <p/>
     * The targeted flow may end in the target node/pin of each uncertainty scenario. For each scenario, a flow context
     * application is created that changes the flow from the source node's source pin to the scenario's target pin if
     * and only if the scenario's context value is present. The flow context type is named after the targeted flow and
     * contains one context value for the current destination and one context value per scenario destination. If at
     * least one scenario replaces the assignments, the assignments of the flow's source behavior are modeled
     * analogously to the behavior uncertainty transformation using replacing behaviors and behavior context
     * applications on the source node. Note that the analysis explores both context dimensions independently, such
     * that combinations of destinations and assignment states that are not described by a single scenario may be
     * explored as well.
     * @param connectorUncertaintySource Connector uncertainty to transform
     * @param dataDictionary Data dictionary to add the replacing behaviors to
     * @param context Context to add the transformed uncertainty to
     */
    private void transformConnectorUncertainty(DFDConnectorUncertaintySource connectorUncertaintySource, DataDictionary dataDictionary, Context context) {
        Flow flow = connectorUncertaintySource.getTargetFlow();
        Node sourceNode = flow.getSourceNode();
        Behavior behavior = sourceNode.getBehavior();
        List<AbstractAssignment> currentAssignments = connectorUncertaintySource.getTargetAssignments();
        List<DFDConnectorUncertaintyScenario> scenarios = connectorUncertaintySource.getScenarios();

        ContextType contextType = getOrCreateContextType(context, getEntityName(flow));
        createExploredContextValue(context, contextType, getEntityName(flow.getDestinationNode()));
        boolean assignmentsAreReplaced = false;
        for (int i = 0; i < scenarios.size(); i++) {
            DFDConnectorUncertaintyScenario scenario = scenarios.get(i);
            ContextValue scenarioValue = createExploredContextValue(context, contextType, getEntityName(scenario.getTargetNode()));
            if (flow.getSourcePin() != null && scenario.getTargetPin() != null) {
                createFlowContextApplication(context, flow, scenario.getTargetNode() , scenario.getTargetPin(), scenarioValue, contextType);
            }
            assignmentsAreReplaced |= !sameAssignments(currentAssignments, scenario.getTargetAssignments());
        }

        if (assignmentsAreReplaced) {
            ContextType assignmentContextType = getOrCreateContextType(context, getEntityName(behavior));
            createExploredContextValue(context, assignmentContextType, getAssignmentStateName(currentAssignments, DEFAULT_ASSIGNMENT_STATE_NAME));
            for (int i = 0; i < scenarios.size(); i++) {
                DFDConnectorUncertaintyScenario scenario = scenarios.get(i);
                ContextValue scenarioValue = createExploredContextValue(context, assignmentContextType, getAssignmentStateName(scenario.getTargetAssignments(), "scenario" + (i + 1)));
                Behavior replacingBehavior = createReplacingBehavior(behavior, currentAssignments, scenario.getTargetAssignments(), dataDictionary);
                createBehaviorContextApplication(context, sourceNode, replacingBehavior, scenarioValue, assignmentContextType);
            }
        }
    }

    /**
     * Transforms an external uncertainty into a node context application on the targeted node.
     * <p/>
     * The targeted node's properties may be replaced by the properties of each uncertainty scenario. The context
     * type is named after the label type of the targeted properties and contains one context value for the current
     * (first) property and one context value per scenario property. The current property is removed from the node
     * such that it is provided by the context instead.
     * @param externalUncertaintySource External uncertainty to transform
     * @param dataFlowDiagram Data flow diagram containing the targeted node
     * @param context Context to add the transformed uncertainty to
     */
    private void transformExternalUncertainty(DFDExternalUncertaintySource externalUncertaintySource, DataFlowDiagram dataFlowDiagram, Context context) {
        Node node = externalUncertaintySource.getTarget();
        List<Label> label = externalUncertaintySource.getTargetProperties();
        if (label.isEmpty()) {
            this.logger.warn(String.format("Skipping external uncertainty '%s': The targeted node does not have any targeted properties", externalUncertaintySource));
            return;
        }
        LabelType labelType = (LabelType) label.getFirst().eContainer();
        // TODO: Modularize to multiple label

        ContextType contextType = getOrCreateContextType(context, getEntityName(labelType));

        Node modifiedNode = dataFlowDiagram.getNodes().stream().filter(it -> it.equals(node)).findAny().orElseThrow();
        modifiedNode.getProperties().remove(label.getFirst());

        // Default
        createExploredContextValue(context, contextType, getEntityName(label.getFirst()));

        for (DFDExternalUncertaintyScenario scenario : externalUncertaintySource.getScenarios()) {
            List<Label> replacingLabel = scenario.getTargetProperties();
            if (replacingLabel.isEmpty()) {
                this.logger.warn(String.format("Skipping scenario of external uncertainty '%s': The scenario does not replace any properties", externalUncertaintySource));
                continue;
            }
            createExploredContextValue(context, contextType, getEntityName(replacingLabel.getFirst()));
        }

        DFDNodeContextApplication contextApplication = ContextFactory.eINSTANCE.createDFDNodeContextApplication();
        contextApplication.setNode(node);
        contextApplication.setContextType(contextType);
        context.getContextDefinitions().add(contextApplication);
    }

    /**
     * Transforms an interface uncertainty into flow context applications on the targeted flow.
     * <p/>
     * The targeted flow may end in the target node/pin of each uncertainty scenario. For each scenario, a flow context
     * application is created that changes the flow from the source node's source pin to the scenario's target pin if
     * and only if the scenario's context value is present. The context type is named after the targeted flow and
     * contains one context value for the current destination and one context value per scenario destination, such that
     * the analysis explores all possible destinations of the flow.
     * @param interfaceUncertaintySource Interface uncertainty to transform
     * @param context Context to add the transformed uncertainty to
     */
    private void transformInterfaceUncertainty(DFDInterfaceUncertaintySource interfaceUncertaintySource, Context context) {
        Flow flow = interfaceUncertaintySource.getTargetFlow();
        Node sourceNode = flow.getSourceNode();
        List<DFDInterfaceUncertaintyScenario> scenarios = interfaceUncertaintySource.getScenarios();

        ContextType contextType = getOrCreateContextType(context, getEntityName(flow));
        createExploredContextValue(context, contextType, getEntityName(flow.getDestinationNode()));
        for (DFDInterfaceUncertaintyScenario scenario : scenarios) {
            ContextValue scenarioValue = createExploredContextValue(context, contextType, getEntityName(scenario.getTargetNode()));
            if (flow.getSourcePin() != null && scenario.getTargetInPin() != null) {
                createFlowContextApplication(context, flow, scenario.getTargetNode(), scenario.getTargetInPin(), scenarioValue, contextType);
            }
        }
    }

    private ContextType getOrCreateContextType(Context context, String name) {
        return context.getContextTypes().stream()
                .filter(contextType -> contextType.getName().equals(name))
                .findFirst()
                .orElseGet(() -> {
                    ContextType contextType = ContextFactory.eINSTANCE.createContextType();
                    contextType.setName(name);
                    context.getContextTypes().add(contextType);
                    return contextType;
                });
    }

    /**
     * Creates a context value with a context binding that does not contain any predicates.
     * <p/>
     * A binding without predicates never matches a vertex during the analysis, such that the context value is
     * treated as unresolved and explored as one of multiple possible states. This corresponds to the semantics of
     * ABUNAI uncertainty scenarios, whose activation is not determined by the model itself.
     * @param context Context to add the created context binding to
     * @param contextType Context type to add the created context value to
     * @param name Name of the created context value
     * @return Returns the created context value, or the existing context value if the context type already contains
     *          a value with the given name
     */
    private ContextValue createExploredContextValue(Context context, ContextType contextType, String name) {
        return contextType.getContextValue().stream()
                .filter(contextValue -> contextValue.getName().equals(name))
                .findFirst()
                .orElseGet(() -> {
                    ContextValue contextValue = ContextFactory.eINSTANCE.createContextValue();
                    contextValue.setName(name);
                    contextValue.setContextType(contextType);
                    ContextBinding contextBinding = ContextFactory.eINSTANCE.createContextBinding();
                    context.getContextBindings().add(contextBinding);
                    contextValue.setContextBinding(contextBinding);
                    return contextValue;
                });
    }

    /**
     * Determines whether two assignment lists contain the same assignments, regardless of their order.
     * <p/>
     * The assignments may be cross-resource references that are still unresolved proxies, so the assignments
     * are compared by their unique identifier instead of by object equality.
     * @param assignmentsA First assignment list
     * @param assignmentsB Second assignment list
     * @return Returns true if both assignment lists contain exactly the same assignments
     */
    private boolean sameAssignments(List<AbstractAssignment> assignmentsA, List<AbstractAssignment> assignmentsB) {
        if (assignmentsA.size() != assignmentsB.size()) {
            return false;
        }
        Set<String> identifiers = assignmentsA.stream()
                .map(EcoreUtil::getID)
                .collect(Collectors.toSet());
        return assignmentsB.stream()
                .allMatch(assignment -> identifiers.contains(EcoreUtil.getID(assignment)));
    }

    private void createFlowContextApplication(Context context, Flow targetFlow, Node replacingDestinationNode, Pin replacingDestination, ContextValue requiredContext, ContextType contextType) {
        DFDFlowContextApplication contextApplication = ContextFactory.eINSTANCE.createDFDFlowContextApplication();
        contextApplication.setTargetFlow(targetFlow);
        contextApplication.setReplacingDestinationNode(replacingDestinationNode);
        contextApplication.setReplacingDestination(replacingDestination);
        contextApplication.setRequiredContext(requiredContext);
        contextApplication.setContextType(contextType);
        context.getContextDefinitions().add(contextApplication);
    }

    private void createBehaviorContextApplication(Context context, Node node, Behavior replacingBehavior, ContextValue requiredContext, ContextType contextType) {
        DFDBehaviorContextApplication contextApplication = ContextFactory.eINSTANCE.createDFDBehaviorContextApplication();
        contextApplication.setNode(node);
        contextApplication.setReplacingBehavior(replacingBehavior);
        contextApplication.setRequiredContext(requiredContext);
        contextApplication.setContextType(contextType);
        context.getContextDefinitions().add(contextApplication);
    }

    /**
     * Creates a replacing behavior for the given targeted behavior and adds it to the given data dictionary.
     * <p/>
     * The replacing behavior contains copies of the targeted behavior's pins and assignments: the targeted
     * behavior's assignments minus the replaced ones, plus the replacing assignments. All pins referenced by
     * assignments are mapped to the corresponding pins of the replacing behavior by their name, such that the
     * replacing behavior is self-contained and the original model elements are not modified.
     * @param targetBehavior Behavior whose assignments are replaced
     * @param replacedAssignments Assignments of the targeted behavior that are replaced
     * @param replacingAssignments Assignments that replace the replaced ones
     * @param dataDictionary Data dictionary to add the replacing behavior to
     * @return Returns the created replacing behavior
     */
    private Behavior createReplacingBehavior(Behavior targetBehavior, List<AbstractAssignment> replacedAssignments, List<AbstractAssignment> replacingAssignments, DataDictionary dataDictionary) {
        Behavior replacingBehavior = datadictionaryFactory.eINSTANCE.createBehavior();
        replacingBehavior.setId(UUID.randomUUID().toString());
        replacingBehavior.setEntityName(targetBehavior.getEntityName());
        targetBehavior.getInPin().forEach(inPin -> replacingBehavior.getInPin().add(copyWithNewIds(inPin)));
        targetBehavior.getOutPin().forEach(outPin -> replacingBehavior.getOutPin().add(copyWithNewIds(outPin)));

        Set<String> replacedIdentifiers = replacedAssignments.stream()
                .map(EcoreUtil::getID)
                .collect(Collectors.toSet());
        targetBehavior.getAssignment()
                .stream()
                .filter(assignment -> !replacedIdentifiers.contains(EcoreUtil.getID(assignment)))
                .forEach(assignment -> replacingBehavior.getAssignment().add(copyAssignment(assignment, replacingBehavior)));
        replacingAssignments.forEach(assignment -> replacingBehavior.getAssignment().add(copyAssignment(assignment, replacingBehavior)));

        dataDictionary.getBehavior().add(replacingBehavior);
        return replacingBehavior;
    }

    /**
     * Creates a copy of the given assignment whose pins are mapped to the corresponding pins of the given behavior
     * by their name. The copy and its contained elements receive new identifiers, such that the original model
     * elements are not modified and no identifier conflicts occur in the generated model.
     * @param assignment Assignment to copy
     * @param replacingBehavior Behavior whose pins the copied assignment's pins are mapped to
     * @return Returns the created assignment copy
     */
    private AbstractAssignment copyAssignment(AbstractAssignment assignment, Behavior replacingBehavior) {
        AbstractAssignment copy = copyWithNewIds(assignment);
        copy.setOutputPin(findPin(replacingBehavior.getOutPin(), copy.getOutputPin()));
        if (copy instanceof Assignment assignmentCopy) {
            remapInputPins(assignmentCopy.getInputPins(), List.copyOf(assignmentCopy.getInputPins()), replacingBehavior);
        } else if (copy instanceof ForwardingAssignment forwardingCopy) {
            remapInputPins(forwardingCopy.getInputPins(), List.copyOf(forwardingCopy.getInputPins()), replacingBehavior);
        }
        return copy;
    }

    private void remapInputPins(List<Pin> targetPins, List<Pin> originalPins, Behavior replacingBehavior) {
        targetPins.clear();
        for (Pin originalPin : originalPins) {
            targetPins.add(findPin(replacingBehavior.getInPin(), originalPin));
        }
    }

    private Pin findPin(List<Pin> pins, Pin pin) {
        return pins.stream()
                .filter(it -> it.getEntityName().equals(pin.getEntityName()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(String.format("The behavior does not have a pin named '%s'", pin.getEntityName())));
    }

    private <T extends EObject> T copyWithNewIds(T object) {
        T copy = EcoreUtil.copy(object);
        assignNewIds(copy);
        return copy;
    }

    private void assignNewIds(EObject object) {
        if (object instanceof Entity entity) {
            entity.setId(UUID.randomUUID().toString());
        }
        object.eContents().forEach(this::assignNewIds);
    }

    private String getAssignmentStateName(List<AbstractAssignment> assignments, String fallback) {
        String name = assignments.stream()
                .map(AbstractAssignment::getEntityName)
                .filter(entityName -> entityName != null && !entityName.isEmpty() && !entityName.equals(DEFAULT_ENTITY_NAME))
                .collect(Collectors.joining("_"));
        return name.isEmpty() ? fallback : name;
    }

    private String getEntityName(Entity entity) {
        String entityName = entity.getEntityName();
        if (entityName != null && !entityName.isEmpty() && !entityName.equals(DEFAULT_ENTITY_NAME)) {
            return entityName;
        }
        String id = entity.getId();
        if (id != null && !id.isEmpty()) {
            return id;
        }
        return "unnamed";
    }

    private void setupResources(Class<? extends Plugin> pluginActivator, String modelProjectName) {
        this.resources.getPackageRegistry()
                .put(dataflowdiagramPackage.eNS_URI, dataflowdiagramPackage.eINSTANCE);
        this.resources.getResourceFactoryRegistry()
                .getExtensionToFactoryMap()
                .put(dataflowdiagramPackage.eNAME, new XMIResourceFactoryImpl());
        this.resources.getPackageRegistry()
                .put(datadictionaryPackage.eNS_URI, datadictionaryPackage.eINSTANCE);
        this.resources.getResourceFactoryRegistry()
                .getExtensionToFactoryMap()
                .put(datadictionaryPackage.eNAME, new XMIResourceFactoryImpl());
        this.resources.getPackageRegistry()
                .put(UncertaintyPackage.eNS_URI, UncertaintyPackage.eINSTANCE);
        this.resources.getResourceFactoryRegistry()
                .getExtensionToFactoryMap()
                .put(UncertaintyPackage.eNAME, new XMIResourceFactoryImpl());
        this.resources.getPackageRegistry()
                .put(ContextPackage.eNS_URI, ContextPackage.eINSTANCE);
        this.resources.getResourceFactoryRegistry()
                .getExtensionToFactoryMap()
                .put(ContextPackage.eNAME, new XMIResourceFactoryImpl());
        EcorePlugin.ExtensionProcessor.process((ClassLoader)null);

        try {
            StandaloneInitializerBuilder initializationBuilder = StandaloneInitializerBuilder.builder();
            initializationBuilder.registerProjectURI(pluginActivator, modelProjectName, "target/classes");
            initializationBuilder.build().init();
            this.logger.info("Successfully initialized standalone environment for the data flow analysis.");
        } catch (StandaloneInitializationException e) {
            this.logger.error("Could not initialize analysis", e);
            throw new IllegalStateException("Could not initialize analysis");
        }
    }

    private EObject loadModelContent(URI modelURI) {
        Resource resource = this.resources.getResource(modelURI, true);
        if (resource == null) {
            throw new IllegalArgumentException(String.format("Model with URI %s could not be loaded", modelURI));
        } else if (resource.getContents()
                .isEmpty()) {
            throw new IllegalArgumentException(String.format("Model with URI %s is empty", modelURI));
        } else {
            if (!resource.getErrors()
                    .isEmpty()) {
                logger.error("Error loading resource: " + String.valueOf(resource.getErrors()));
            }

            if (!resource.getErrors()
                    .isEmpty()) {
                logger.error("Errors occurred during loading a model:");
                logger.error(resource.getErrors()
                        .stream()
                        .map(Resource.Diagnostic::getMessage)
                        .toList());
            }

            return (EObject) resource.getContents()
                    .get(0);

        }
    }
}
