// written by .github/site-releases.sh of core-utils: the releases behind the stable addresses
(function () {
  var to = { "latest-internal/": "21.102.1/", "latest/": "21.101.1/" };
  var base = "/core-utils/", path = location.pathname;
  if (path.indexOf(base) !== 0) return;
  var rest = path.substring(base.length);
  for (var alias in to) {
    if (rest.indexOf(alias) === 0 && to[alias] !== "/") {
      location.replace(base + to[alias] + rest.substring(alias.length) + location.search + location.hash);
      return;
    }
  }
})();
