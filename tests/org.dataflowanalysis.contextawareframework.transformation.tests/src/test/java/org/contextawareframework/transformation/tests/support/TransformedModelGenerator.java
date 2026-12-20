package org.contextawareframework.transformation.tests.support;

import org.contextawareframework.transformation.tests.SaveTest;
import org.contextawareframework.transformation.tests.VariantMergeTest;
import org.dataflowanalysis.examplemodels.results.dfd.DFDExampleModelResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Saves the transformed example models and the merged TUHH variants into the transformation test models project, one folder per model. {@link SaveTest} and {@link VariantMergeTest} compare the output of the transformation against these files.
 * <p>
 * Run it again only when the output of the transformation changes on purpose, and commit the new files. It must run with the tests module as working directory, which is the default in Maven and IntelliJ.
 */
public final class TransformedModelGenerator {
    // relative to the tests module
    private static final Path TEST_MODELS_PROJECT = Path.of("../org.dataflowanalysis.contextawareframework.transformation.testmodels");
    private static final Path RESOURCES_FOLDER = TransformedModelGenerator.TEST_MODELS_PROJECT.resolve("src/main/resources");
    private static final Path MODELS_FOLDER = TransformedModelGenerator.RESOURCES_FOLDER.resolve("models");

    private TransformedModelGenerator() {
    }

    /**
     * Transforms each example model and saves it into its own folder, e.g. {@code models/OnlineShop/}. Merges each
     * group of TUHH variants with the same structure and saves it into its own folder, e.g.
     * {@code models/TUHH-Models/jferrater/jferrater_0_2_7_8/}, with one context per variant.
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

        List<List<String>> variantGroups = TestModels.tuhhVariantGroups().toList();
        for (List<String> variantNames : variantGroups) {
            Path folder = TransformedModelGenerator.RESOURCES_FOLDER.resolve(TestModels.tuhhCatalogueFolder(variantNames));
            Files.createDirectories(folder);

            TestModels.saveTuhhVariants(TestModels.mergeTuhhVariants(variantNames), variantNames, folder);
            System.out.println("Saved " + folder.toAbsolutePath().normalize());
        }
    }
}
