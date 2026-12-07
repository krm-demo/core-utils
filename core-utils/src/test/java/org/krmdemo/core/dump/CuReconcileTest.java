package org.krmdemo.core.dump;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CuReconcileTest {

    record User(int id, String name, List<String> roles) {
    }

    @Test
    void equalValues() {
        CuReconcile rec = CuReconcile.of(new java.util.TreeMap<>(Map.of("a", 1, "b", List.of(1.0, "x"))),
            Map.of("b", List.of(1, "x"), "a", 1.00));
        assertThat(rec.isEqual()).as("numbers by value, keys in any order").isTrue();
        assertThat(rec.changes()).isEmpty();
        assertThat(rec.summary()).isEqualTo("0 added, 0 removed, 0 changed");
        assertThat(rec.yaml().text()).as("the text of the left side").isEqualTo("  a: 1\n  b:\n  - 1.0\n  - x");
    }

    @Test
    void addedRemovedChanged() {
        Map<String, Object> before = Map.of("name", "Ann", "age", 7, "tags", List.of("a", "b"), "old", true);
        Map<String, Object> after = Map.of("name", "Anna", "age", 7, "tags", List.of("a", "b", "c"), "new", "x");
        CuReconcile rec = CuReconcile.of(new java.util.TreeMap<>(before), new java.util.TreeMap<>(after));
        assertThat(rec.changes()).map(CuReconcile.Change::toString).containsExactly(
            "~ $.name: \"Ann\" -> \"Anna\"",
            "- $.old: true",
            "+ $.tags[2]: \"c\"",
            "+ $.new: \"x\"");
        assertThat(rec.summary()).isEqualTo("2 added, 1 removed, 1 changed");
        assertThat(rec.yaml().text()).isEqualTo("""
              age: 7
            - name: Ann
            + name: Anna
            - old: true
            + new: x
              tags:
              - a
              - b
            + - c""");
        assertThat(rec.json().context(0).text()).isEqualTo("""
              ... 2 lines the same
            -   "name": "Ann",
            +   "name": "Anna",
            -   "old": true,
            +   "new": "x",
              ... 3 lines the same
            +     "c"
              ... 2 lines the same""");
    }

    @Test
    void matchByKeyAndIgnore() {
        List<User> before = List.of(new User(1, "Ann", List.of("admin", "dev")), new User(2, "Bob", List.of()),
            new User(3, "Eve", List.of()));
        List<User> after = List.of(new User(3, "Eve", List.of()), new User(1, "Anna", List.of("dev", "admin", "qa")),
            new User(4, "Max", List.of()));
        CuReconcile byIndex = CuReconcile.of(before, after);
        assertThat(byIndex.changes()).hasSize(11);
        CuReconcile rec = CuReconcile.of(before, after).matchBy("$", "id").unordered("$[*].roles");
        assertThat(rec.changes()).map(CuReconcile.Change::toString).containsExactly(
            "~ $[?(@.id == 1)].name: \"Ann\" -> \"Anna\"",
            "+ $[?(@.id == 1)].roles[*]: \"qa\"",
            "- $[?(@.id == 2)]: {\"id\":2,\"name\":\"Bob\",\"roles\":[]}",
            "+ $[?(@.id == 4)]: {\"id\":4,\"name\":\"Max\",\"roles\":[]}");
        assertThat(rec.yaml().text()).isEqualTo("""
              - id: 1
            -   name: Ann
            +   name: Anna
                roles:
                - admin
                - dev
            - - id: 2
            -   name: Bob
            -   roles: []
            +   - qa
              - id: 3
                name: Eve
                roles: []
            + - id: 4
            +   name: Max
            +   roles: []""");
        assertThat(rec.ignore("$[*].name", "$[*].roles").changes()).map(CuReconcile.Change::toString)
            .containsExactly("- $[?(@.id == 2)]: {\"id\":2}", "+ $[?(@.id == 4)]: {\"id\":4}");
        assertThat(CuReconcile.of(before, after).ignore("$[*].name", "$[*].roles", "$[*].id").isEqual()).isTrue();
    }

    @Test
    void namesThatNeedBracketsAndTypeChanges() {
        CuReconcile rec = CuReconcile.of(Map.of("a b", 1, "x", Map.of("k", 1)), Map.of("a b", "1", "x", List.of(1)));
        assertThat(rec.changes()).map(CuReconcile.Change::toString).containsExactlyInAnyOrder(
            "~ $['a b']: 1 -> \"1\"", "~ $.x: {\"k\":1} -> [1]");
    }

    @Test
    void renderings() {
        CuReconcile rec = CuReconcile.of(Map.of("a", 1), Map.of("a", 2));
        assertThat(rec.yaml().ansi()).isEqualTo("\u001B[31m- a: 1\u001B[0m\n\u001B[32m+ a: 2\u001B[0m");
        assertThat(rec.yaml().html()).contains("cu-reconcile-removed", "#ffebe9", "cu-reconcile-added", "#dafbe1")
            .startsWith("<pre class=\"cu-dump cu-reconcile cu-dump-yaml\"");
        assertThat(rec.yaml().htmlPage("t")).contains("<title>t</title>", "1 added".replace("1 added", "0 added, 0 removed, 1 changed"));
        assertThat(rec.changesTree().toString())
            .isEqualTo("[{\"kind\":\"changed\",\"path\":\"$.a\",\"before\":1,\"after\":2}]");
        assertThat(rec.toString()).isEqualTo("~ $.a: 1 -> 2");
    }

    @Test
    void wrongArguments() {
        assertThatThrownBy(() -> CuReconcile.of(1, 2).ignore("$..[")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageStartingWith("not a JsonPath: $..[");
        assertThatThrownBy(() -> CuReconcile.of(1, 2).matchBy("$")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("no key");
        assertThat(CuReconcile.of(1, 2).changes()).map(CuReconcile.Change::toString).containsExactly("~ $: 1 -> 2");
    }
}
