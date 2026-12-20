package org.dataflowanalysis.contextawareframework.transformation.variant;

import org.dataflowanalysis.contextawareframework.metamodel.Context.Context;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextBinding;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextType;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextValue;
import org.dataflowanalysis.contextawareframework.transformation.DFDAddContext;
import org.eclipse.emf.ecore.util.EcoreUtil;

import java.util.List;
import java.util.Set;

/**
 * This class provides functionality to generate variants of a context.
 * In each variant, the elements of a context DFD are bound to other values of the same context types, so that one
 * DFD can be analyzed in several contexts.
 * Alternatively, context types can be left unbound, so that the context-aware analysis explores all their values.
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
        // TODO: generate a context for each combination of context values

        return List.of(context);
    }

    /**
     * Creates a copy of the context in which the given context types are unbound.
     * <p>
     * The copy keeps the context types, their values and the context applications, but drops the bindings of the
     * given types. The context-aware analysis then explores every value of these types with
     * {@code ContextAwareFlowGraphCollection#exploreContext()}. The given context is not changed.
     *
     * @param context          the bound context, e.g. created by {@link DFDAddContext}
     * @param contextTypeNames the names of the context types to unbind, e.g. {@code Location}
     * @return the copied context with the given context types unbound
     */
    public Context unbindContextTypes(Context context, Set<String> contextTypeNames) {
        // the copy references the same DFD nodes, only the context itself is copied
        Context copy = EcoreUtil.copy(context);

        for (ContextType contextType : copy.getContextTypes()) {
            if (!contextTypeNames.contains(contextType.getName())) {
                continue;
            }
            for (ContextValue contextValue : contextType.getContextValue()) {
                ContextBinding binding = contextValue.getContextBinding();
                if (binding != null) {
                    // clears both sides of the bidirectional reference
                    contextValue.setContextBinding(null);
                    copy.getContextBindings().remove(binding);
                }
            }
        }

        return copy;
    }
}
