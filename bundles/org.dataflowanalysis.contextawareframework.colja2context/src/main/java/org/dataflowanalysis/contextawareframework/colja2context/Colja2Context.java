package org.dataflowanalysis.contextawareframework.colja2context;

import mdpa.gdpr.dfdconverter.GDPR2DFD;
import mdpa.gdpr.metamodel.GDPR.GDPRPackage;
import mdpa.gdpr.metamodel.GDPR.LegalAssessmentFacts;
import mdpa.gdpr.metamodel.contextproperties.ContextpropertiesFactory;
import mdpa.gdpr.metamodel.contextproperties.ContextpropertiesPackage;
import mdpa.gdpr.metamodel.contextproperties.ScopeDependentAssessmentFacts;
import org.apache.log4j.Logger;
import org.dataflowanalysis.analysis.utils.LoggerManager;
import org.dataflowanalysis.analysis.utils.ResourceUtils;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysis;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysisBuilder;
import org.dataflowanalysis.contextawareframework.analysis.resource.URIContextAwareResourceProvider;
import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextFactory;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextPackage;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryPackage;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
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
import java.util.Map;

public class Colja2Context {
    private Logger logger = LoggerManager.getLogger(Colja2Context.class);
    private ResourceSet resources = new ResourceSetImpl();

    public ContextAwareDataFlowAnalysis buildDataFlowAnalysis(Class<? extends Plugin> pluginActivator, String modelProjectName,
            String gdprModel, String contextPropertiesModel) {
        setupResources(pluginActivator, modelProjectName);

        LegalAssessmentFacts legalAssessmentFacts = (LegalAssessmentFacts) this.loadModelContent(ResourceUtils.createRelativePluginURI(gdprModel, modelProjectName));
        GDPR2DFD gdpr2DFD = new GDPR2DFD(legalAssessmentFacts);
        gdpr2DFD.transform();

        Path outputDirectory = Paths.get("target", "generated-models", modelProjectName).toAbsolutePath();

        URI dataFlowDiagramURI = createOutputURI(outputDirectory, gdprModel, "generated.dataflowdiagram");
        Resource dataFlowDiagramResource = resources.createResource(dataFlowDiagramURI);
        DataFlowDiagram dataFlowDiagram = gdpr2DFD.getDataFlowDiagram();

        URI dataDictionaryURI = createOutputURI(outputDirectory, gdprModel, "generated.datadictionary");
        Resource dataDictionaryResource = resources.createResource(dataDictionaryURI);
        DataDictionary dataDictionary = gdpr2DFD.getDataDictionary();

        ScopeDependentAssessmentFacts scopeDependentAssessmentFacts = (ScopeDependentAssessmentFacts) this.loadModelContent(ResourceUtils.createRelativePluginURI(contextPropertiesModel, modelProjectName));

        URI contextURI = createOutputURI(outputDirectory, contextPropertiesModel, "generated.context");
        Resource contextResource = resources.createResource(contextURI);
        Context context = ContextFactory.eINSTANCE.createContext();

        transform(dataFlowDiagram, dataDictionary, scopeDependentAssessmentFacts, context);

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

    private void transform(DataFlowDiagram dataFlowDiagram, DataDictionary dataDictionary, ScopeDependentAssessmentFacts scopeDependentAssessmentFacts , Context context) {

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
                .put(GDPRPackage.eNS_URI, GDPRPackage.eINSTANCE);
        this.resources.getResourceFactoryRegistry()
                .getExtensionToFactoryMap()
                .put(GDPRPackage.eNAME, new XMIResourceFactoryImpl());
        this.resources.getPackageRegistry()
                .put(ContextpropertiesPackage.eNS_URI, ContextpropertiesPackage.eINSTANCE);
        this.resources.getResourceFactoryRegistry()
                .getExtensionToFactoryMap()
                .put(ContextpropertiesPackage.eNAME, new XMIResourceFactoryImpl());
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
