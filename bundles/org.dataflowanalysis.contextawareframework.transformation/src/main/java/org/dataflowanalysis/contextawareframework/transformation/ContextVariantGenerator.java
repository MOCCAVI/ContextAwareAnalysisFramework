package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;

import java.util.List;

/**
 * This class provides functionality to generate variants of a context.
 * In each variant, the elements of a context DFD are bound to other values of the same context types, so that one
 * DFD can be analyzed in several contexts.
 */
public class ContextVariantGenerator {
    /**
     * Generates variants of the given context by going through its context types and their values.
     * <p>
     * Each variant is a context that binds the elements to a different combination of context values.
     * Currently no variants are generated yet; the list only contains the given context.
     *
     * @param context the context to generate variants from, e.g. created by {@link DFDAddContext}
     * @return the generated contexts
     */
    public List<Context> generateContexts(Context context) {
        DFDAddContext addContext = new DFDAddContext();

        // TODO: generate a context for each combination of context values

        return List.of(context);
    }
}
