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
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextPackage;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextType;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextValue;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDNodeContextApplication;
import org.dataflowanalysis.dfd.datadictionary.AbstractAssignment;
import org.dataflowanalysis.dfd.datadictionary.Behavior;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.Label;
import org.dataflowanalysis.dfd.datadictionary.LabelType;
import org.dataflowanalysis.dfd.datadictionary.Pin;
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
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import tools.mdsd.library.standalone.initialization.StandaloneInitializationException;
import tools.mdsd.library.standalone.initialization.StandaloneInitializerBuilder;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

public class Abunai2Context {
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
            DFDUncertaintySource dfdUncertaintySource = (DFDUncertaintySource) uncertaintySource;
            switch (dfdUncertaintySource) {
                case DFDBehaviorUncertaintySource behaviorUncertaintySource -> {
                    Behavior behavior = behaviorUncertaintySource.getTarget();
                    List<AbstractAssignment> assignments = behaviorUncertaintySource.getTargetAssignments();
                    for (DFDBehaviorUncertaintyScenario scenario : behaviorUncertaintySource.getScenarios()) {
                        List<AbstractAssignment> replacingAssignments = scenario.getTargetAssignments();
                    }
                    throw new RuntimeException("Not yet implemented");
                }
                case DFDComponentUncertaintySource componentUncertaintySource -> {
                    Node node = componentUncertaintySource.getTarget();
                    for (DFDComponentUncertaintyScenario scenario : componentUncertaintySource.getScenarios()) {
                        Node replacingNode = scenario.getTarget();
                    }
                    throw new RuntimeException("Not yet implemented");
                }
                case DFDConnectorUncertaintySource connectorUncertaintySource -> {
                    Flow flow = connectorUncertaintySource.getTargetFlow();
                    List<AbstractAssignment> assignments = connectorUncertaintySource.getTargetAssignments();
                    for (DFDConnectorUncertaintyScenario scenario : connectorUncertaintySource.getScenarios()) {
                        Node node = scenario.getTargetNode();
                        Pin pin = scenario.getTargetPin();
                        List<AbstractAssignment> replacingAssignments = scenario.getTargetAssignments();
                    }
                    throw new RuntimeException("Not yet implemented");
                }
                case DFDExternalUncertaintySource externalUncertaintySource -> {
                    Node node = externalUncertaintySource.getTarget();
                    List<Label> label = externalUncertaintySource.getTargetProperties();
                    LabelType labelType = (LabelType) label.getFirst().eContainer();
                    // TODO: Modularize to multiple label

                    ContextType contextType = ContextFactory.eINSTANCE.createContextType();
                    contextType.setName(labelType.getEntityName());
                    context.getContextTypes().add(contextType);

                    Node modifiedNode = dataFlowDiagram.getNodes().stream().filter(it -> it.equals(node)).findAny().orElseThrow();
                    modifiedNode.getProperties().remove(label.getFirst());

                    // Default
                    ContextValue contextValueDefault = ContextFactory.eINSTANCE.createContextValue();
                    contextValueDefault.setName(label.getFirst().getEntityName());
                    contextValueDefault.setContextType(contextType);

                    for (DFDExternalUncertaintyScenario scenario : externalUncertaintySource.getScenarios()) {
                        List<Label> replacingLabel = scenario.getTargetProperties();
                        ContextValue contextValue = ContextFactory.eINSTANCE.createContextValue();
                        contextValue.setName(replacingLabel.getFirst().getEntityName());
                        contextValue.setContextType(contextType);
                    }

                    DFDNodeContextApplication contextApplication = ContextFactory.eINSTANCE.createDFDNodeContextApplication();
                    contextApplication.setNode(node);
                    contextApplication.setContextType(contextType);
                    context.getContextDefinitions().add(contextApplication);
                }
                case DFDInterfaceUncertaintySource interfaceUncertaintySource -> {
                    Flow flow = interfaceUncertaintySource.getTargetFlow();
                    for(DFDInterfaceUncertaintyScenario scenario : interfaceUncertaintySource.getScenarios()) {
                        Pin inPin = scenario.getTargetInPin();
                        Node node = scenario.getTargetNode();
                    }
                    throw new RuntimeException("Not yet implemented");
                }
                default -> throw new IllegalArgumentException("Unknown uncertainty source!");
            }
        }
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
