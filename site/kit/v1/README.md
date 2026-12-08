# The krm-demo header kit, version 1 (a copy)

A copy of `head.css` and `fonts/` of the header kit of krm-demo.org
([krm-demo-org-site/site/kit/v1](https://github.com/krm-demo/krm-demo-org-site/tree/dcce8985d62b/site/kit/v1), the
markup and the rules are in its README). The build copies them next to the self-contained reports (tests, coverage,
JavaDoc) under `krm-kit/`, so the header looks right without krm-demo.org (Jenkins artifacts, a local folder). Online
pages (the release catalog, os-matrix, the gallery) link `https://krm-demo.org/kit/v1/head.css` instead.

To update: copy the files of the kit again (`v1` never breaks its markup; a new major version is `kit/v2/`).
