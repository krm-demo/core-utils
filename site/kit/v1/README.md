# The krm-demo header kit, version 1 (a copy)

A copy of `head.css` and `fonts/` of the header kit of krm-demo.org
([krm-demo-org-site/site/kit/v1](https://github.com/krm-demo/krm-demo-org-site/tree/aff5e225ae64/site/kit/v1), the
markup and the rules are in its README). The build copies them next to the self-contained reports (tests, coverage,
JavaDoc, the gallery) under `krm-kit/`, so the header looks right without krm-demo.org (Jenkins artifacts, a local folder).
The online pages (the release catalog, os-matrix, the index of `/main/`) get a copy in their own `krm-kit/` too: a
stylesheet of krm-demo.org would load from GitHub Pages, but its fonts would not (krm-demo.org sends no CORS headers),
and `head.js` cannot read the skin cookie of krm-demo.org on another site anyway.

To update: copy the files of the kit again (`v1` never breaks its markup; a new major version is `kit/v2/`).

This copy is ahead of the kit by two additive pieces. A breadcrumb level between the project and the page,
`<a class="krm-page krm-up" href="../index.html">main</a><span class="krm-sep">/</span>` before the page, keeps its
width while the page gives way. And the stamp `krm-aside krm-stamp` (when the page was made and the
CI run that made it, in two small lines; on phones it gets shorter, on the narrowest screens it goes): the markup is
in the comment above it in `head.css`. A plain `krm-aside` now gives way (an ellipsis) instead of running over the
wordmark on narrow screens. Old markup looks as before.
