# th-tool recipes: tasks from work

The [examples of the help](../../../th-tool/README.md#examples) show every feature of th-tool, one at a time. The
recipes here start from a task instead: real input, the command, and what it prints. Each command runs as written
in bash and zsh, on Ubuntu, Red Hat, macOS and Windows (Git Bash), in this directory, and prints exactly what is
shown below: the test `RecipesIT` checks it (`./gradlew :th-tool:cliExamplesTest`).

- [A summary of open pull requests](#a-summary-of-open-pull-requests): JSON of `gh` piped into a Markdown template
- [Config drift between staging and production](#config-drift-between-staging-and-production): what differs, besides
  what must differ

More recipes are planned in [#172](https://github.com/krm-demo/core-utils/issues/172).

## A summary of open pull requests

**The task:** a table of the open pull requests for the summary of a GitHub Actions run, a mail or a chat.
`gh pr list --json ...` gives the data as JSON; th-tool reads it from the standard input (`--var-file prs=-`) and
renders a Markdown template with it. No `jq`, no script.

The input, [pr-summary/prs.json](pr-summary/prs.json), is what `gh` prints (a copy, so the recipe works without a
network):

```bash
gh pr list --json number,title,url,author,isDraft,labels,createdAt > prs.json
```

The template, [pr-summary/summary.md.th](pr-summary/summary.md.th): Markdown with `[(${...})]` for values and
`<th:block th:each>` for the rows:

```text
### Open pull requests: [(${prs.size()})], [(${prs.{? isDraft}.size()})] of them drafts

| PR | Title | Author | Labels | Opened |
|---|---|---|---|---|
<th:block th:each="pr : ${prs}">| [(${'[#' + pr.number + '](' + pr.url + ')'})] | [(${pr.title})][(${pr.isDraft} ? ' (draft)' : '')] | @[(${pr.author.login})] | [(${#strings.listJoin(pr.labels.{name}, ', ')})] | [(${pr.createdAt.substring(0, 10)})] |
</th:block>
```

Expressions are [OGNL](https://commons.apache.org/dormant/commons-ognl/language-guide.html): `prs.{? isDraft}` selects
the drafts, `pr.labels.{name}` takes the name of every label.

```console
$ cat prs.json | th-tool process --var-file prs=- summary.md.th
### Open pull requests: 3, 1 of them drafts

| PR | Title | Author | Labels | Opened |
|---|---|---|---|---|
| [#42](https://github.com/acme/shop/pull/42) | Retry the upload when S3 answers 503 | @ann | bug | 2026-12-08 |
| [#45](https://github.com/acme/shop/pull/45) | Dark theme for the checkout page (draft) | @bob | ui, help wanted | 2026-12-10 |
| [#47](https://github.com/acme/shop/pull/47) | Bump jackson to 2.21.0 | @dependabot |  | 2026-12-11 |

```

Rendered, that is [pr-summary/summary.md](pr-summary/summary.md):

> ### Open pull requests: 3, 1 of them drafts
>
> | PR | Title | Author | Labels | Opened |
> |---|---|---|---|---|
> | [#42](https://github.com/acme/shop/pull/42) | Retry the upload when S3 answers 503 | @ann | bug | 2026-12-08 |
> | [#45](https://github.com/acme/shop/pull/45) | Dark theme for the checkout page (draft) | @bob | ui, help wanted | 2026-12-10 |
> | [#47](https://github.com/acme/shop/pull/47) | Bump jackson to 2.21.0 | @dependabot |  | 2026-12-11 |

In a workflow, straight into the summary of the run:

```yaml
- run: gh pr list --json number,title,url,author,isDraft,labels,createdAt | th-tool process --var-file prs=- summary.md.th >> "$GITHUB_STEP_SUMMARY"
  env:
    GH_TOKEN: ${{ github.token }}
```

`th-tool` there is any way to run it: `jbang th-tool@krm-demo/core-utils`, the native binary, or the action
`krm-demo/core-utils/.github/actions/th-tool` (see [th-tool/README.md](../../../th-tool/README.md#install)).

## Config drift between staging and production

**The task:** two environments should run the same configuration, apart from what must differ (host names, the time
of the deployment). What else differs? The files are not even in the same format: staging is YAML, production JSON.

The input: [config-drift/staging.yaml](config-drift/staging.yaml) and
[config-drift/production.json](config-drift/production.json). `th-tool diff` compares them as data, not as text: the
order of the properties and the format do not matter. `--ignore` leaves out what must differ, and
`--match-by '$.services=name'` matches the services by their names, not by their positions in the list (production
lists them in another order).

Every difference, with its JsonPath, one per line:

```console
$ th-tool diff --format changes --ignore '$..deployedAt' --ignore '$..url' --match-by '$.services=name' staging.yaml production.json
~ $.app.version: "2.14.0" -> "2.13.2"
~ $.database.pool.min: 2 -> 5
~ $.features.darkTheme: true -> false
~ $.services[?(@.name == 'search')].timeoutMs: 800 -> 1500
- $.services[?(@.name == 'emails')]: {"name":"emails","timeoutMs":2000}
```

Production is one version behind, has a bigger pool, the dark theme off, a longer timeout of search, and no `emails`
service at all.

The same in context, like `git diff` (one unchanged line around each change; on a terminal in colors, with a
summary):

```console
$ th-tool diff --context 1 --ignore '$..deployedAt' --ignore '$..url' --match-by '$.services=name' staging.yaml production.json
  ... 1 line the same
    name: shop
-   version: 2.14.0
+   version: 2.13.2
  database:
    pool:
-     min: 2
+     min: 5
      max: 10
  features:
-   darkTheme: true
+   darkTheme: false
    newCheckout: true
  ... 3 lines the same
  - name: search
-   timeoutMs: 800
+   timeoutMs: 1500
- - name: emails
-   timeoutMs: 2000
```

In CI, `--exit-code` makes a drift fail the step (exit code 3, like `git diff --exit-code`), and the log shows why:

```console
$ th-tool diff --exit-code --format changes --ignore '$..deployedAt' --ignore '$..url' --match-by '$.services=name' staging.yaml production.json
~ $.app.version: "2.14.0" -> "2.13.2"
~ $.database.pool.min: 2 -> 5
~ $.features.darkTheme: true -> false
~ $.services[?(@.name == 'search')].timeoutMs: 800 -> 1500
- $.services[?(@.name == 'emails')]: {"name":"emails","timeoutMs":2000}
```

A config that a service gives over HTTP comes in through the standard input: `-` in place of a file, like
`curl -s https://staging.example.com/config.json | th-tool diff --format changes - production.json`.
