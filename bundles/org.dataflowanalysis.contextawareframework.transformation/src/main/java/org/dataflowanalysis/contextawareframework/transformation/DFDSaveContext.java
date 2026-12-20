package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.converter.dfd2web.DataFlowDiagramAndDictionary;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceImpl;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * This class provides functionality to save a context DFD into a folder.
 * It saves the result of {@link DFDAddContext#createContextDataFlowDiagram} as a .context file, so that it can be loaded again, e.g. by the context-aware analysis.
 */
public class DFDSaveContext {
    /** Name of the files written by {@link #save(ContextDataFlowDiagramUtil, URI)}. */
    public static final String DEFAULT_NAME = "diagram";

    private static final String DATA_FLOW_DIAGRAM_EXTENSION = ".dataflowdiagram";
    private static final String DATA_DICTIONARY_EXTENSION = ".datadictionary";
    private static final String CONTEXT_EXTENSION = ".context";

    /** File name of the data flow diagram written by {@link #save(ContextDataFlowDiagramUtil, URI)}. */
    public static final String DATA_FLOW_DIAGRAM_FILE = DFDSaveContext.DEFAULT_NAME + DFDSaveContext.DATA_FLOW_DIAGRAM_EXTENSION;

    /** File name of the data dictionary written by {@link #save(ContextDataFlowDiagramUtil, URI)}. */
    public static final String DATA_DICTIONARY_FILE = DFDSaveContext.DEFAULT_NAME + DFDSaveContext.DATA_DICTIONARY_EXTENSION;

    /** File name of the first context written by {@link #save(ContextDataFlowDiagramUtil, URI)}. */
    public static final String CONTEXT_FILE = DFDSaveContext.DEFAULT_NAME + DFDSaveContext.CONTEXT_EXTENSION;

    /**
     * Saves a context DFD into a folder, with the files named {@value #DEFAULT_NAME}: the data flow diagram as
     * {@value #DATA_FLOW_DIAGRAM_FILE}, the data dictionary as {@value #DATA_DICTIONARY_FILE} and the first context as
     * {@value #CONTEXT_FILE}.
     *
     * @param contextDFD the context DFD to save
     * @param folder     the folder to save into, as a file URI, e.g. {@code URI.createFileURI("/path/to/OnlineShop")}
     * @throws IOException if a file cannot be written
     * @see #save(ContextDataFlowDiagramUtil, URI, String)
     */
    public void save(ContextDataFlowDiagramUtil contextDFD, URI folder) throws IOException {
        save(contextDFD, folder, DFDSaveContext.DEFAULT_NAME);
    }

    /**
     * Saves a context DFD into a folder, with the files named after {@code name}: e.g. for {@code OnlineShop}, the data
     * flow diagram as {@code OnlineShop.dataflowdiagram}, the data dictionary as {@code OnlineShop.datadictionary} and
     * the first context as {@code OnlineShop.context}. Further contexts are saved as {@code OnlineShop-1.context},
     * {@code OnlineShop-2.context}, and so on.
     * <p>
     * The data flow diagram and data dictionary are saved with {@link DataFlowDiagramAndDictionary#save}. The files
     * reference each other with relative paths, so the folder can be moved as a whole.
     * <p>
     * Note: the data flow diagram, the data dictionary and the contexts are moved to the new files, so saving their
     * resources again writes into the given folder.
     *
     * @param contextDFD the context DFD to save
     * @param folder     the folder to save into, as a file URI, e.g. {@code URI.createFileURI("/path/to/OnlineShop")}
     * @param name       the name of the files, without file extension
     * @throws IOException if a file cannot be written
     * @see #save(ContextDataFlowDiagramUtil, URI, String, List)
     */
    public void save(ContextDataFlowDiagramUtil contextDFD, URI folder, String name) throws IOException {
        List<String> contextNames = new ArrayList<>();
        for (int i = 0; i < contextDFD.getContexts().size(); i++) {
            contextNames.add(i == 0 ? name : name + "-" + i);
        }
        save(contextDFD, folder, name, contextNames);
    }

    /**
     * Saves a context DFD into a folder like {@link #save(ContextDataFlowDiagramUtil, URI, String)}, but with a name
     * for each context: e.g. for {@code jferrater_2}, the context is saved as {@code jferrater_2.context}.
     *
     * @param contextDFD   the context DFD to save
     * @param folder       the folder to save into, as a file URI, e.g. {@code URI.createFileURI("/path/to/OnlineShop")}
     * @param name         the name of the data flow diagram and data dictionary files, without file extension
     * @param contextNames the names of the context files without file extension, one for each context in its order
     * @throws IOException              if a file cannot be written
     * @throws IllegalArgumentException if there is not exactly one name for each context
     */
    public void save(ContextDataFlowDiagramUtil contextDFD, URI folder, String name, List<String> contextNames)
            throws IOException {
        List<Context> contexts = contextDFD.getContexts();
        if (contextNames.size() != contexts.size()) {
            throw new IllegalArgumentException("Expected " + contexts.size() + " context names, but got " + contextNames.size());
        }

        DataFlowDiagram dfd = contextDFD.getDfd();
        DataDictionary dd = contextDFD.getDd();

        // resolve all references first, otherwise they would still point to the files the model was loaded from
        // TODO: check that it doesn't resolve the references of the original files
        EcoreUtil.resolveAll(dfd);
        EcoreUtil.resolveAll(dd);

        // the DFA moves the data flow diagram and data dictionary into new files in a new resource set
        contextDFD.getModel().save(folder.toFileString(), name);
        ResourceSet resourceSet = dfd.eResource().getResourceSet();

        // save the contexts only after the DFD has its new location, so they reference its nodes relatively
        for (int i = 0; i < contexts.size(); i++) {
            Resource resource = moveToFile(contexts.get(i), folder.appendSegment(contextNames.get(i) + DFDSaveContext.CONTEXT_EXTENSION),
                    resourceSet);
            resource.save(Map.of(XMLResource.OPTION_ENCODING, "UTF-8"));
        }
    }

    // Moves a model into a file: its resource gets the new location, or a new resource is created if the model is not in a resource yet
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
