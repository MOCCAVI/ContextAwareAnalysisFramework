package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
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
    public static final String DATA_FLOW_DIAGRAM_FILE = DEFAULT_NAME + DATA_FLOW_DIAGRAM_EXTENSION;

    /** File name of the data dictionary written by {@link #save(ContextDataFlowDiagramUtil, URI)}. */
    public static final String DATA_DICTIONARY_FILE = DEFAULT_NAME + DATA_DICTIONARY_EXTENSION;

    /** File name of the first context written by {@link #save(ContextDataFlowDiagramUtil, URI)}. */
    public static final String CONTEXT_FILE = DEFAULT_NAME + CONTEXT_EXTENSION;

    /**
     * Saves a context DFD into a folder, with the files named {@value #DEFAULT_NAME}: the data flow diagram as
     * {@value #DATA_FLOW_DIAGRAM_FILE}, the data dictionary as {@value #DATA_DICTIONARY_FILE} and the first context as
     * {@value #CONTEXT_FILE}.
     *
     * @param contextDFD the context DFD to save
     * @param folder     the folder to save into, e.g. {@code URI.createFileURI("/path/to/OnlineShop")}
     * @throws IOException if a file cannot be written
     * @see #save(ContextDataFlowDiagramUtil, URI, String)
     */
    public void save(ContextDataFlowDiagramUtil contextDFD, URI folder) throws IOException {
        save(contextDFD, folder, DEFAULT_NAME);
    }

    /**
     * Saves a context DFD into a folder, with the files named after {@code name}: e.g. for {@code OnlineShop}, the data
     * flow diagram as {@code OnlineShop.dataflowdiagram}, the data dictionary as {@code OnlineShop.datadictionary} and
     * the first context as {@code OnlineShop.context}. Further contexts are saved as {@code OnlineShop-1.context},
     * {@code OnlineShop-2.context}, and so on.
     * <p>
     * The files reference each other with relative paths, so the folder can be moved as a whole.
     * <p>
     * Note: the data flow diagram, the data dictionary and the contexts are moved to the new files, so saving their
     * resources again writes into the given folder.
     *
     * @param contextDFD the context DFD to save
     * @param folder     the folder to save into, e.g. {@code URI.createFileURI("/path/to/OnlineShop")}
     * @param name       the name of the files, without file extension
     * @throws IOException if a file cannot be written
     */
    public void save(ContextDataFlowDiagramUtil contextDFD, URI folder, String name) throws IOException {
        DataFlowDiagram dfd = contextDFD.getDfd();
        DataDictionary dd = contextDFD.getDd();

        // resolve all references first, otherwise they would still point to the files the model was loaded from
        // TODO: check that it doesn't resolve the references of the original files
        EcoreUtil.resolveAll(dfd);
        EcoreUtil.resolveAll(dd);

        // keep new files in the resource set of the DFD, if it was loaded from a file
        ResourceSet resourceSet = Optional.ofNullable(dfd.eResource())
                .map(Resource::getResourceSet)
                .orElseGet(ResourceSetImpl::new);

        // move file into correct folder and add resource to list
        List<Resource> resources = new ArrayList<>();
        resources.add(moveToFile(dfd, folder.appendSegment(name + DATA_FLOW_DIAGRAM_EXTENSION), resourceSet));
        resources.add(moveToFile(dd, folder.appendSegment(name + DATA_DICTIONARY_EXTENSION), resourceSet));

        // add .context files as resource from list of contexts with different names per context
        List<Context> contexts = contextDFD.getContexts();
        for (int i = 0; i < contexts.size(); i++) {
            String contextName = i == 0 ? name : name + "-" + i;
            resources.add(moveToFile(contexts.get(i), folder.appendSegment(contextName + CONTEXT_EXTENSION), resourceSet));
        }

        // save only after all files have their new location, so the references between them are relative
        for (Resource resource : resources) {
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
