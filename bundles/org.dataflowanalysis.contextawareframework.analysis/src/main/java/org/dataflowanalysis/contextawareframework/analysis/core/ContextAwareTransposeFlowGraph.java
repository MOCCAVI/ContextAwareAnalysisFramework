package org.dataflowanalysis.contextawareframework.analysis.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.dataflowanalysis.analysis.core.AbstractTransposeFlowGraph;
import org.dataflowanalysis.analysis.core.AbstractVertex;
import org.dataflowanalysis.analysis.dfd.core.DFDTransposeFlowGraph;
import org.dataflowanalysis.analysis.dfd.core.DFDTransposeFlowGraphFinder;
import org.dataflowanalysis.analysis.dfd.core.DFDVertex;
import org.dataflowanalysis.analysis.dfd.resource.DFDResourceProvider;
import org.dataflowanalysis.contextawareframework.analysis.context.FlowGraphContext;
import org.dataflowanalysis.contextawareframework.analysis.context.VertexContext;
import org.dataflowanalysis.contextawareframework.metamodel.Context.ContextApplication;
import org.dataflowanalysis.contextawareframework.metamodel.Context.DFDFlowContextApplication;
import org.dataflowanalysis.dfd.datadictionary.Behavior;
import org.dataflowanalysis.dfd.datadictionary.Pin;
import org.dataflowanalysis.dfd.datadictionary.datadictionaryFactory;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;
import org.dataflowanalysis.dfd.dataflowdiagram.External;
import org.dataflowanalysis.dfd.dataflowdiagram.Flow;
import org.dataflowanalysis.dfd.dataflowdiagram.Node;
import org.dataflowanalysis.dfd.dataflowdiagram.Store;
import org.dataflowanalysis.dfd.dataflowdiagram.dataflowdiagramFactory;
import org.eclipse.emf.ecore.util.EcoreUtil;

public class ContextAwareTransposeFlowGraph extends DFDTransposeFlowGraph {
    private FlowGraphContext flowGraphContext;
    private DFDResourceProvider resourceProvider;

    public ContextAwareTransposeFlowGraph(AbstractVertex<?> sink, FlowGraphContext flowGraphContext) {
        super(sink);
        this.flowGraphContext = flowGraphContext;
    }

    public List<ContextAwareTransposeFlowGraph> exploreContext() {
        List<ContextAwareTransposeFlowGraph> exploredTransposeFlowGraph = new ArrayList<>();
        exploredTransposeFlowGraph.add(this);
        for (ContextAwareVertex originalVertex : this.getVertices().parallelStream().filter(ContextAwareVertex.class::isInstance).map(ContextAwareVertex.class::cast).toList()) {
            exploredTransposeFlowGraph = this.applyVertexAlternative(originalVertex, exploredTransposeFlowGraph);
        }
        List<ContextAwareTransposeFlowGraph> result = new ArrayList<>();
        for (ContextAwareTransposeFlowGraph explored : exploredTransposeFlowGraph) {
            if (!explored.isAffectedByFlow()) {
                result.add(explored);
                continue;
            }
            result.addAll(this.computeTFGReplacements(explored));
        }
        return result;
    }

    private boolean isAffectedByFlow() {
        return this.getVertices().stream()
                .filter(ContextAwareVertex.class::isInstance)
                .map(ContextAwareVertex.class::cast)
                .anyMatch(ContextAwareVertex::affectsFlow);
    }

    private List<DFDFlowContextApplication> getFlowContextApplications() {
        return this.getVertices().parallelStream()
                .filter(ContextAwareVertex.class::isInstance)
                .map(ContextAwareVertex.class::cast)
                .map(it -> it.getVertexContext().getAppliedContext())
                .flatMap(List::stream)
                .filter(DFDFlowContextApplication.class::isInstance)
                .map(DFDFlowContextApplication.class::cast)
                .toList();
    }

    private List<ContextAwareTransposeFlowGraph> applyVertexAlternative(ContextAwareVertex originalVertex,  List<ContextAwareTransposeFlowGraph> contextAwareTransposeFlowGraphs) {
        List<ContextAwareTransposeFlowGraph> result = new ArrayList<>();
        for (ContextAwareTransposeFlowGraph contextAwareTransposeFlowGraph : contextAwareTransposeFlowGraphs) {
            ContextAwareVertex vertex = contextAwareTransposeFlowGraph.getVertices().parallelStream()
                    .filter(ContextAwareVertex.class::isInstance)
                    .map(ContextAwareVertex.class::cast)
                    .filter(it -> it.getReferencedElement().getId().equals(originalVertex.getReferencedElement().getId()))
                    .findAny().orElseThrow();
            for (ContextAwareVertex replacement : vertex.exploreContext()) {
                Map<DFDVertex, DFDVertex> mapping = new HashMap<>();
                mapping.put(vertex, replacement);
                result.add((ContextAwareTransposeFlowGraph) contextAwareTransposeFlowGraph.copy(mapping));
            }
        }
        return result;
    }

    private List<ContextAwareTransposeFlowGraph> computeTFGReplacements(ContextAwareTransposeFlowGraph transposeFlowGraph) {
        List<ContextAwareTransposeFlowGraph> result = new ArrayList<>();
        result.add(transposeFlowGraph);
        for (DFDFlowContextApplication flowContextApplication : transposeFlowGraph.getFlowContextApplications()) {
            for (ContextAwareTransposeFlowGraph oldTransposeFlowGraph : result) {
                result.remove(oldTransposeFlowGraph);
                Flow targetFlow = flowContextApplication.getTargetFlow();
                Pin replacingPin = flowContextApplication.getReplacingDestination();
                Node replacingNode = flowContextApplication.getReplacingDestinationNode();
                result.addAll(this.computeChangedFlows(oldTransposeFlowGraph, targetFlow, replacingPin, replacingNode));
            }
        }
        return result;
    }

    private List<ContextAwareTransposeFlowGraph> computeChangedFlows(ContextAwareTransposeFlowGraph transposeFlowGraph, Flow targetFlow, Pin replacingPin, Node replacingNode) {
        Optional<ContextAwareVertex> commonVertex = transposeFlowGraph.getVertices().stream()
                .filter(ContextAwareVertex.class::isInstance)
                .map(ContextAwareVertex.class::cast)
                .filter(it -> it.getReferencedElement().equals(targetFlow.getSourceNode()))
                .findAny();
        if (commonVertex.isEmpty()) {
            return List.of((ContextAwareTransposeFlowGraph) transposeFlowGraph.copy(new HashMap<>()));
        }

        Map<Pin, DFDVertex> copiedPinDFDVertexMap = new HashMap<>();
        commonVertex.get().getPinDFDVertexMap().keySet()
                .forEach(key -> copiedPinDFDVertexMap.put(key, commonVertex.get().getPinDFDVertexMap().get(key).copy(new IdentityHashMap<>())));
        DFDVertex copiedVertex = new ContextAwareVertex(commonVertex.get().getReferencedElement(), copiedPinDFDVertexMap, new HashMap<>(commonVertex.get().getPinFlowMap()), commonVertex.get().getVertexContext());

        DFDTransposeFlowGraphFinder finder = new DFDTransposeFlowGraphFinder(this.resourceProvider);
        List<ContextAwareTransposeFlowGraph> followingFlowGraphs = finder.findTransposeFlowGraphs(List.of(replacingNode)).stream()
                .map(it -> new ContextAwareTransposeFlowGraph(it.getSink(), flowGraphContext))
                .toList();

        Flow replacingFlow = EcoreUtil.copy(targetFlow);
        replacingFlow.setDestinationNode(replacingNode);
        replacingFlow.setDestinationPin(replacingPin);
        ((DataFlowDiagram)targetFlow.eContainer()).getFlows().add(replacingFlow);

        followingFlowGraphs.stream()
                .map(it -> it.getVertices().stream()
                        .filter(vertex -> vertex.getReferencedElement().equals(replacingNode))
                        .findAny().orElseThrow())
                .filter(DFDVertex.class::isInstance)
                .map(DFDVertex.class::cast)
                .forEach(vertex -> {
                    vertex.getPinFlowMap().remove(targetFlow.getDestinationPin());
                    vertex.getPinFlowMap().put(replacingPin, replacingFlow);
                    vertex.getPinDFDVertexMap().remove(targetFlow.getDestinationPin());
                    vertex.getPinDFDVertexMap().put(replacingPin, copiedVertex.copy(new IdentityHashMap<>()));
                });

        return followingFlowGraphs;
    }

    /**
     * Evaluates the transpose flow graph, beginning at the sink
     * @return Returns a new evaluated transpose flow graph with references to evaluated vertices
     */
    @Override
    public AbstractTransposeFlowGraph evaluate() {
        ContextAwareVertex newSink = ((ContextAwareVertex) sink).copy(new IdentityHashMap<>());
        newSink.unify(new HashSet<>());
        newSink.evaluateDataFlow();
        return new ContextAwareTransposeFlowGraph(newSink, flowGraphContext);
    }

    @Override
    public AbstractTransposeFlowGraph copy() {
        return this.copy(new IdentityHashMap<>());
    }

    @Override
    public AbstractTransposeFlowGraph copy(Map<DFDVertex, DFDVertex> mapping) {
        ContextAwareVertex copiedSink = (ContextAwareVertex) mapping.getOrDefault(sink, ((ContextAwareVertex) sink).copy(mapping));
        copiedSink.unify(new HashSet<>());
        return new ContextAwareTransposeFlowGraph(copiedSink, flowGraphContext);
    }

}
