package org.dataflowanalysis.contextawareframework.transformation;

import org.dataflowanalysis.dfd.datadictionary.DataDictionary;
import org.dataflowanalysis.dfd.dataflowdiagram.DataFlowDiagram;

/**
 * A data flow diagram together with the data dictionary it references.
 *
 * @param dfd the data flow diagram
 * @param dd  the data dictionary containing the labels and behaviors of the diagram
 */
public record DFDModel(DataFlowDiagram dfd, DataDictionary dd) {
}
