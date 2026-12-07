package org.krmdemo.thtool;

import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.krmdemo.core.dump.DumpUtils;
import org.krmdemo.core.io.CuFiles;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParentCommand;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;
import java.util.SortedSet;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingInt;
import static org.krmdemo.core.collect.CuCollectors.toSortedSet;
import static org.krmdemo.core.io.CuFiles.copyFile;
import static org.krmdemo.core.io.CuFiles.saveFileContent;

/**
 * Sub-command {@code process} of <b>{@code th-tool}</b> that transforms the input-templates
 * by {@link ThymeleafTool#templateEngine Thymeleaf-Engine} with {@link ThymeleafTool#varsCtx th-tool variables}
 */
@Command(name = "process-dir",
    header = "Render a directory of templates into another directory",
    sortOptions = false,
    usageHelpWidth = ThToolHelp.WIDTH,
    synopsisHeading = "%nUsage: ",
    descriptionHeading = "%n",
    description = {
        "Renders a directory of templates into another directory, keeping the relative paths:",
        "every file is a template, or only those that match the PATTERNs (the rest are copied as they are).",
        "The result is the same as @|bold th-tool process|@ of each file, and the files are rendered in",
        "parallel (--threads). Every broken template is reported, not only the first, in the order of the",
        "files. Without --output-dir, it only lists what it would do."
    },
    parameterListHeading = "%n@|bold Parameters:|@%n",
    optionListHeading = "%n@|bold Options:|@%n"
)
@Slf4j
public class ThymeleafToolProcDir implements Callable<Integer> {

    @ParentCommand
    ThymeleafTool tt;

    @Option(
        names = {"-i", "--input-dir"},
        paramLabel = "DIR",
        required = true,
        description = "the directory of templates")
    File inputLocation;

    @Option(
        names = {"-o", "--output-dir"},
        paramLabel = "DIR",
        description = "the directory to write into (created when missing)")
    File outputLocation;

    @Option(
        names = {"--clean-output"},
        description = {"delete everything in --output-dir first", "(only when there is something to write)"})
    boolean cleanOutput;

    @Option(
        names = {"--threads"},
        paramLabel = "N",
        description = {"how many files are rendered at once (default: the number of processors);",
            "@|yellow 1|@: one after another"})
    Integer threads;

    @Parameters(
        paramLabel = "PATTERN",
        description = {
            "the files to render, like @|yellow *.html|@ or @|yellow /docs/*.md|@ (globs relative to",
            "--input-dir), or @|yellow glob:...|@ and @|yellow regex:...|@ of FileSystem#getPathMatcher;",
            "@|yellow !PATTERN|@: the matching files are copied as they are",
            "(default: every file is rendered)"
        },
        arity = "0..*"
    )
    String[] matcherPatterns;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Show this help message and exit.")
    boolean usageHelpRequested;

    /**
     * Entry-point of Pico-Cli Command {@code process-dir}
     *
     * @return zero if everything is processed successfully and non-zero otherwise
     */
    @Override
    public Integer call() {
        if (!Objects.requireNonNull(inputLocation).isDirectory()) {
            throw ThToolException.usage(String.format("--input-dir %s: %s", inputLocation,
                    inputLocation.exists() ? "not a directory" : "no such directory"),
                "a relative path starts at the current directory '" + new File("").getAbsolutePath() + "'");
        }
        int threadCount = threads == null ? Runtime.getRuntime().availableProcessors() : threads;
        if (threadCount < 1) {
            throw ThToolException.usage("--threads " + threads + ": at least 1",
                "--threads 1 renders one file after another; without --threads, as many as there are processors");
        }
        tt.initVars();
        tt.templateEngine.addTemplateResolver(ThymeleafToolProc.fileResolver());
        tt.varsCtx.getThToolHelper().setInputDir(inputLocation);

        Result result = new Result();
        log.info("- processing result before --> {}", DumpUtils.dumpAsJsonTxt(result));
        if (outputLocation == null) {
            System.out.printf("dry run (no --output-dir): %d files would be rendered and %d copied as they are%n",
                result.countToProcess(), result.countToCopy());
            result.processPairs.forEach(pair -> System.out.printf("  %-6s %s%n", pair.isProcessing() ? "render" : "copy",
                inputLocation.toPath().relativize(pair.getInput().toPath())));
            return 0;
        }
        if (result.countTotal() > 0 && cleanOutput) {
            int removedCount = CuFiles.removeSilent(outputLocation);
            log.info("- output directory has been cleaned ({} items were removed)", removedCount);
        }

        handleAll(result.processPairs, threadCount);
        log.info("- processing result after ---> {}", DumpUtils.dumpAsJsonTxt(result));

        // every broken template is reported (not only the first), like a compiler does
        List<String> errors = result.processPairs.stream()
            .map(Result.Pair::getError).filter(Objects::nonNull).toList();
        if (!errors.isEmpty()) {
            errors.forEach(error -> System.err.print(ThToolHelp.colored(tt.ansi, error)));
            System.err.printf("%d of %d templates failed%n", errors.size(), result.countToProcess());
            return ThToolException.EXIT_ERROR;
        }
        System.out.printf("rendered %d and copied %d files: %s -> %s%n",
            result.countToProcess(), result.countToCopy(), inputLocation, outputLocation);
        return 0;
    }

    /**
     * Renders and copies the files: on the threads of a pool of its own (not the common pool of parallel streams,
     * which Maven and Gradle share), or in this thread for {@code --threads 1}. The variables are only read while
     * templates render; the input file and directory of each thread are thread-local.
     */
    private void handleAll(List<Result.Pair> pairs, int threadCount) {
        int poolSize = Math.min(threadCount, pairs.size());
        if (poolSize <= 1) {
            pairs.forEach(Result.Pair::handle);
            return;
        }
        log.info("- rendering {} files on {} threads", pairs.size(), poolSize);
        ThymeleafToolCtx.Helper helper = tt.varsCtx.getThToolHelper();
        AtomicInteger number = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(poolSize, task -> {
            Thread thread = new Thread(task, "th-tool-render-" + number.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
        try {
            List<Future<?>> futures = new ArrayList<>(pairs.size());
            for (Result.Pair pair : pairs) {
                futures.add(pool.submit(() -> {
                    helper.setInputDir(inputLocation);
                    try {
                        pair.handle();
                    } finally {
                        helper.setInputFile(null);
                    }
                }));
            }
            for (Future<?> future : futures) {
                future.get();
            }
        } catch (ExecutionException ex) {
            if (ex.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            } else if (ex.getCause() instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException(ex.getCause());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ThToolException("interrupted while rendering " + inputLocation, "run it again");
        } finally {
            pool.shutdownNow();
        }
    }

    private enum HandleStatus {
        UNHANDLED,
        NO_OUTPUT,
        COPIED,
        PROCESSED,
        FAILED
    }

    @JsonPropertyOrder(alphabetic = true)
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private class Result {

        @JsonGetter("count-total")
        public int countTotal() {
            return processPairs.size();
        }

        @JsonGetter("count-to-process")
        public int countToProcess() {
            return (int) processPairs.stream().filter(Pair::isProcessing).count();
        }

        @JsonGetter("count-to-copy")
        public int countToCopy() {
            return countTotal() - countToProcess();
        }

        @JsonGetter("files-to-process")
        public SortedSet<String> filesToProcess() {
            final Path inputDirPath = inputLocation.toPath().toAbsolutePath();
            return processPairs.stream()
                .filter(Pair::isProcessing)
                .map(pair -> inputDirPath.relativize(pair.input.toPath().toAbsolutePath()))
                .map(String::valueOf)
                .collect(toSortedSet());
        }

        @JsonGetter("result-status-map")
        public EnumMap<HandleStatus, Integer> resultStatusMap() {
            return processPairs.stream().collect(
                groupingBy(
                    Pair::getHandleStatus,
                    () -> new EnumMap<>(HandleStatus.class),  // new EnumMap<>(map) fails when the map is empty
                    summingInt(v -> 1)
                )
            );
        }

        @JsonInclude(JsonInclude.Include.NON_EMPTY)
        private class Pair {
            @Getter private final File input;
            @Getter private final File output;
            @Getter private final boolean processing;
            @Getter private HandleStatus handleStatus = HandleStatus.UNHANDLED;
            @Getter @JsonIgnore private String error;
            private Pair(Path walkPath) {
                Path inputDirPath = inputLocation.toPath().toAbsolutePath();
                Path relativePath = inputDirPath.relativize(walkPath.toAbsolutePath());
                this.input = walkPath.toFile();
                this.output = outputLocation == null ? null
                    : outputLocation.toPath().toAbsolutePath().normalize().resolve(relativePath).toFile();
                this.processing = shouldProcess(walkPath) && !shouldSkip(walkPath);
            }
            private void handle() {
                if (output == null) {
                    handleStatus = HandleStatus.NO_OUTPUT;
                } else if (isProcessing()) {
                    tt.varsCtx.getThToolHelper().setInputFile(input);
                    try {
                        saveFileContent(output, ThymeleafToolProc.process(tt, input));
                        handleStatus = HandleStatus.PROCESSED;
                    } catch (ThToolException ex) {
                        error = ex.report();
                        handleStatus = HandleStatus.FAILED;
                    }
                } else {
                    copyFile(input, output);
                    handleStatus = HandleStatus.COPIED;
                }
            }
        }

        @JsonProperty("match-patterns-to-process")
        final List<String> matchPatternsToProc = new ArrayList<>();

        @JsonProperty("match-patterns-to-skip")
        final List<String> matchPatternsToSkip = new ArrayList<>();

        final List<Pair> processPairs;

        private Result() {
            if (matcherPatterns != null) {
                log.info("- matcherPatterns --> {}", Arrays.toString(matcherPatterns));
                for (String patternStr : matcherPatterns) {
                    if (patternStr.startsWith("!")) {
                        matchPatternsToSkip.add(pathMatcherPattern(patternStr.substring(1)));
                    } else if (patternStr.startsWith(":-:")) {
                        matchPatternsToSkip.add(pathMatcherPattern(patternStr.substring(3)));
                    } else {
                        matchPatternsToProc.add(pathMatcherPattern(patternStr));
                    }
                }
            }
            this.processPairs = buildPairList();
        }

        private String pathMatcherPattern(String patternStr) {
            if (StringUtils.isBlank(patternStr)) {
                throw ThToolException.usage("a PATTERN is blank", "for example: th-tool process-dir -i site -o public '*.html'");
            }
            return switch (patternStr.trim()) {
                case String patternGlob when patternGlob.startsWith("glob:") -> patternGlob;
                case String patternRegex when patternRegex.startsWith("regex:") -> patternRegex;
                case String patternUnknown when patternUnknown.contains(":") -> {
                    String syntaxUnknown = patternUnknown.substring(0, patternUnknown.indexOf(':') + 1);
                    throw ThToolException.usage(String.format(
                        "the PATTERN '%s' starts with '%s', but only 'glob:' and 'regex:' are known",
                        patternUnknown, syntaxUnknown), "for a plain file name, leave out the prefix: '*.html'");
                }
                case String patternFirstSlash when patternFirstSlash.startsWith("/") || patternFirstSlash.startsWith(File.separator) ->
                    "glob:" + globOf(inputLocation) + patternFirstSlash.replace('\\', '/');
                default -> String.format("glob:%s/**%s", globOf(inputLocation), patternStr.trim().replace('\\', '/'));
            };
        }

        private static Stream<PathMatcher> pathMatchers(List<String> matchPatterns) {
            return matchPatterns.stream().map(FileSystems.getDefault()::getPathMatcher);
        }

        private boolean shouldProcess(Path walkPath) {
            if (matchPatternsToProc.isEmpty()) {
                return true;  // <-- if not specified, all files should be processed as Thymeleaf-templates
            }
            return pathMatchers(matchPatternsToProc).anyMatch(
                pathMatcher -> pathMatcher.matches(walkPath)
            );
        }

        private boolean shouldSkip(Path walkPath) {
            if (matchPatternsToSkip.isEmpty()) {
                return false;  // <-- if not specified, nothing should be skipped
            }
            return pathMatchers(matchPatternsToSkip).anyMatch(
                pathMatcher -> pathMatcher.matches(walkPath)
            );
        }

        private List<Pair> buildPairList() {
            try (Stream<Path> walkPathStream = Files.walk(inputLocation.toPath())) {
                return walkPathStream
                    .filter(walkPath -> walkPath.toFile().isFile())
                    .sorted()   // the order of the files, and so of the errors, is the same on every system
                    .map(Pair::new)
                    .toList();
            } catch (IOException ioEx) {
                logException(ioEx, "an exception when creating a list of pairs to process input-dir '%s'", inputLocation);
                return Collections.emptyList();
            }
        }
    }

    // --------------------------------------------------------------------------------------------

    private static void logException(Throwable throwable, String formatString, Object... formatArgs) {
        log.atWarn().setCause(throwable).log(() -> String.format(formatString, formatArgs));
    }

    /**
     * @param dir a directory
     * @return the directory as the start of a glob: with {@code /} (a glob reads {@code \} as an escape, and
     *         on Windows its {@code /} matches the {@code \} of the paths), and its characters that mean
     *         something in a glob escaped
     */
    static String globOf(Object dir) {
        return dir.toString().replace('\\', '/').replaceAll("([*?\\[\\]{}])", "\\\\$1");
    }
}
