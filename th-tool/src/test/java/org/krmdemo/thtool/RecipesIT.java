package org.krmdemo.thtool;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The recipes of {@code examples/th-tool/recipes}: tasks from work, with real input files. Each command runs as
 * written, in bash and zsh (on Windows the bash of Git for Windows), in a copy of the directory of its recipe, and
 * prints exactly the committed file next to it; the page of the recipes shows each command and each output word
 * for word. After an intended change of the output, run the command in the directory of the recipe and commit the
 * file it prints (the failure gives the command).
 */
@Tag("cli-examples")
class RecipesIT {

    /**
     * One command of a recipe.
     *
     * @param dir      the directory of the recipe, in {@link #RECIPES}
     * @param command  the command line as typed in bash or zsh, in that directory
     * @param expected the file of that directory that holds what it prints
     * @param exitCode what it exits with
     */
    record Recipe(String dir, String command, String expected, int exitCode) {
    }

    static final Path RECIPES = Path.of(System.getProperty("cu.root", ".."), "examples/th-tool/recipes");

    /** the options of the config-drift recipe: what must differ between the environments is left out */
    static final String DRIFT = "--ignore '$..deployedAt' --ignore '$..url' --match-by '$.services=name'"
        + " staging.yaml production.json";

    static final List<Recipe> ALL = List.of(
        new Recipe("pr-summary", "cat prs.json | th-tool process --var-file prs=- summary.md.th", "summary.md", 0),
        new Recipe("config-drift", "th-tool diff --format changes " + DRIFT, "changes.txt", 0),
        new Recipe("config-drift", "th-tool diff --context 1 " + DRIFT, "diff.txt", 0),
        new Recipe("config-drift", "th-tool diff --exit-code --format changes " + DRIFT, "changes.txt", 3));

    @TempDir
    Path root;

    @TestFactory
    Stream<DynamicTest> everyRecipePrintsItsCommittedOutput() {
        return Shells.posix().stream().flatMap(shell -> ALL.stream().map(recipe ->
            DynamicTest.dynamicTest(shell.name() + ": " + recipe.dir() + ": " + recipe.command(), () -> run(shell, recipe))));
    }

    private void run(Shells.Shell shell, Recipe recipe) throws IOException, InterruptedException {
        Path dir = Files.createTempDirectory(root, recipe.dir() + "-");
        try (Stream<Path> files = Files.list(RECIPES.resolve(recipe.dir()))) {
            files.forEach(file -> copy(file, dir.resolve(file.getFileName().toString())));
        }
        Shells.Result result = Shells.run(shell, recipe.command(), dir);
        String report = result.report();
        assertThat(result.exitCode()).as("exit code of%n%s", report).isEqualTo(recipe.exitCode());
        assertThat(result.errLines()).as("stderr of%n%s", report).isEmpty();
        assertThat(result.out()).as("""
                the output of%n%s
                should be the committed %s/%s; after an intended change, in that directory: %s > %s""",
                report, RECIPES, recipe.expected(), recipe.command(), recipe.expected())
            .isEqualTo(read(RECIPES.resolve(recipe.dir()).resolve(recipe.expected())));
    }

    @Test
    void thePageShowsEveryCommandAndOutputWordForWord() throws IOException {
        String page = read(RECIPES.resolve("README.md"));
        for (Recipe recipe : ALL) {
            assertThat(page).as("the command of %s", recipe.dir()).contains("$ " + recipe.command() + "\n");
            String output = read(RECIPES.resolve(recipe.dir()).resolve(recipe.expected()));
            assertThat(page).as("the output of %s: %s", recipe.dir(), recipe.command()).contains(output);
        }
    }

    private static void copy(Path from, Path to) {
        try {
            Files.copy(from, to);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** a file as text with {@code \n} line ends: a Windows checkout may have {@code \r\n} */
    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
