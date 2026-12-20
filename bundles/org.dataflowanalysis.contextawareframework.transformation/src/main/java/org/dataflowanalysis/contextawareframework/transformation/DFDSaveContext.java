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
    // TODO: different names for different diagrams
    /** File name of the data flow diagram written by {@link #save(ContextDataFlowDiagramUtil, URI)}. */
    public static final String DATA_FLOW_DIAGRAM_FILE = "dfd.dataflowdiagram";

    /** File name of the data dictionary written by {@link #save(ContextDataFlowDiagramUtil, URI)}. */
    public static final String DATA_DICTIONARY_FILE = "dfd.datadictionary";

    /** File name of the first context written by {@link #save(ContextDataFlowDiagramUtil, URI)}. */
    public static final String CONTEXT_FILE = "dfd.context";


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
    public void save(ContextDataFlowDiagramUtil contextDFD, URI folder) throws IOException {
        DataFlowDiagram dfd = contextDFD.getDfd();
        DataDictionary dd = contextDFD.getDd();

        // resolve all references first, otherwise they would still point to the files the model was loaded from
        // TODO: check that it doesn't resolve the references of the original files
        EcoreUtil.resolveAll(dfd);
        EcoreUtil.resolveAll(dd);

        // TODO: use the DFD wrapper from the DFA instead for dfd and dd
        // keep new files in the resource set of the DFD, if it was loaded from a file
        ResourceSet resourceSet = Optional.ofNullable(dfd.eResource())
                .map(Resource::getResourceSet)
                .orElseGet(ResourceSetImpl::new);

        // move file into correct folder and add resource to list
        List<Resource> resources = new ArrayList<>();
        resources.add(moveToFile(dfd, folder.appendSegment(DATA_FLOW_DIAGRAM_FILE), resourceSet));
        resources.add(moveToFile(dd, folder.appendSegment(DATA_DICTIONARY_FILE), resourceSet));

        // TODO: magic strings?
        // add .context files as resource from list of contexts with different names per context
        List<Context> contexts = contextDFD.getContexts();
        for (int i = 0; i < contexts.size(); i++) {
            String contextFile = i == 0 ? CONTEXT_FILE : "dfd-" + i + ".context";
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
