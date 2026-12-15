package com.boulangerie;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fitness function: the application modules must stay free of dependency cycles, and the kernel modules
 * ({@code shared}, {@code notifications}) must not depend on business modules.
 * Reads the {@code import} lines of the sources, so it does not depend on the Spring Modulith API version.
 */
class ModuleDependencyCycleTest {

    private static final Path ROOT = Path.of("src/main/java/com/boulangerie");
    private static final Pattern IMPORT = Pattern.compile("^import\\s+(?:static\\s+)?com\\.boulangerie\\.(\\w+)\\.", Pattern.MULTILINE);

    @Test
    void businessModulesHaveNoDependencyCycle() throws IOException {
        Map<String, Set<String>> graph = dependencyGraph();

        assertThat(findCycle(graph))
                .as("Cycle de dépendances entre modules (hors shared) : %s", graph)
                .isEmpty();
    }

    @Test
    void kernelModulesDoNotDependOnBusinessModules() throws IOException {
        Map<String, Set<String>> graph = dependencyGraph();

        assertThat(graph.getOrDefault("shared", Set.of())).isEmpty();
        assertThat(graph.getOrDefault("notifications", Set.of())).isEmpty();
    }

    // ---- helpers ------------------------------------------------------------------------------

    static Map<String, Set<String>> dependencyGraph() throws IOException {
        Set<String> modules = new TreeSet<>();
        try (Stream<Path> dirs = Files.list(ROOT)) {
            dirs.filter(Files::isDirectory).forEach(d -> modules.add(d.getFileName().toString()));
        }
        Map<String, Set<String>> graph = new TreeMap<>();
        for (String module : modules) {
            Set<String> targets = new TreeSet<>();
            try (Stream<Path> files = Files.walk(ROOT.resolve(module))) {
                for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                    Matcher m = IMPORT.matcher(Files.readString(file));
                    while (m.find()) {
                        String target = m.group(1);
                        if (modules.contains(target) && !target.equals(module) && !target.equals("shared")) {
                            targets.add(target);
                        }
                    }
                }
            }
            graph.put(module, targets);
        }
        return graph;
    }

    /** Returns one cycle (as a list of modules) or an empty list. */
    static List<String> findCycle(Map<String, Set<String>> graph) {
        Set<String> done = new HashSet<>();
        for (String start : graph.keySet()) {
            List<String> cycle = dfs(start, graph, new ArrayDeque<>(), done);
            if (!cycle.isEmpty()) {
                return cycle;
            }
        }
        return List.of();
    }

    private static List<String> dfs(String node, Map<String, Set<String>> graph, Deque<String> path, Set<String> done) {
        if (path.contains(node)) {
            List<String> cycle = new ArrayList<>(path);
            cycle = cycle.subList(cycle.indexOf(node), cycle.size());
            cycle.add(node);
            return cycle;
        }
        if (!done.add(node)) {
            return List.of();
        }
        path.addLast(node);
        for (String next : graph.getOrDefault(node, Set.of())) {
            List<String> cycle = dfs(next, graph, path, done);
            if (!cycle.isEmpty()) {
                return cycle;
            }
        }
        path.removeLast();
        return List.of();
    }
}
