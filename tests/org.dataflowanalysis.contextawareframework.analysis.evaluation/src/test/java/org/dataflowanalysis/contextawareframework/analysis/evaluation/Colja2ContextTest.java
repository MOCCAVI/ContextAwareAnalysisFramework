package org.dataflowanalysis.contextawareframework.analysis.evaluation;

import mdpa.gdpr.analysis.testmodels.Activator;
import org.apache.log4j.Logger;
import org.dataflowanalysis.analysis.utils.LoggerManager;
import org.dataflowanalysis.contextawareframework.analysis.ContextAwareDataFlowAnalysis;
import org.dataflowanalysis.contextawareframework.colja2context.Colja2Context;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class Colja2ContextTest {
    private final Logger logger = LoggerManager.getLogger(Abunai2ContextTest.class);

    @Test
    public void test() {
        Colja2Context converter = new Colja2Context();
        ContextAwareDataFlowAnalysis analysis = converter.buildDataFlowAnalysis(Activator.class,
                "mdpa.gdpr.analysis.testmodels",
                "models/TrainModel/default.gdpr",
                "models/TrainModel/default.contextproperties");
        analysis.initializeAnalysis();

        var flowGraphs = analysis.findFlowGraphs();
        var extendedFlowGraphs = flowGraphs.exploreContext();
        extendedFlowGraphs.evaluate();
    }
}
