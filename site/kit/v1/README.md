# The krm-demo header kit, version 1 (a copy)

A copy of `head.css` and `fonts/` of the header kit of krm-demo.org
([krm-demo-org-site/site/kit/v1](https://github.com/krm-demo/krm-demo-org-site/tree/aff5e225ae64/site/kit/v1), the
markup and the rules are in its README). The build copies them next to the self-contained reports (tests, coverage,
JavaDoc, the gallery) under `krm-kit/`, so the header looks right without krm-demo.org (Jenkins artifacts, a local folder).
The online pages (the release catalog, os-matrix, the index of `/main/`) get a copy in their own `krm-kit/` too: a
stylesheet of krm-demo.org would load from GitHub Pages, but its fonts would not (krm-demo.org sends no CORS headers),
and `head.js` cannot read the skin cookie of krm-demo.org on another site anyway.

To update: copy the files of the kit again (`v1` never breaks its markup; a new major version is `kit/v2/`).
