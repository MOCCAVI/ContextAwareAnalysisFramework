package org.contextawareframework.transformation.tests;

import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Saves the transformed example models into the transformation test models project, one folder per model. {@link SaveTest} compares the output of the transformation against these files.
 * <p>
 * Run it again only when the output of the transformation changes on purpose, and commit the new files. It must run with the tests module as working directory, which is the default in Maven and IntelliJ.
 */
public final class TransformedModelGenerator {
    // relative to the tests module
    private static final Path TEST_MODELS_PROJECT = Path.of("../org.dataflowanalysis.contextawareframework.transformation.testmodels");
    private static final Path MODELS_FOLDER = TransformedModelGenerator.TEST_MODELS_PROJECT.resolve("src/main/resources/models");


    private TransformedModelGenerator() {
    }

    /**
     * Transforms each example model and saves it into its own folder, e.g. {@code models/OnlineShop/}.
     *
     * @param args not used
     * @throws IOException if a file cannot be written
     */
    public static void main(String[] args) throws IOException {
        // check if test model project exists
        if (!Files.isDirectory(TransformedModelGenerator.TEST_MODELS_PROJECT)) {
            throw new IllegalStateException("Test models project not found at " + TransformedModelGenerator.TEST_MODELS_PROJECT.toAbsolutePath()
                    + ", run the generator from the tests module");
        }

        List<DFDExampleModelResult> examples = TestModels.examplesWithExpectedViolations().toList();
        for (DFDExampleModelResult example : examples) {
            Path folder = TransformedModelGenerator.MODELS_FOLDER.resolve(example.getModelName());
            Files.createDirectories(folder);

            TestModels.save(TestModels.transform(TestModels.loadExampleModel(example)), folder);
            System.out.println("Saved " + folder.toAbsolutePath().normalize());
        }
    }
}
