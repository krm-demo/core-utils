// Renders the output of the {@cu.dot} taglet in JavaDoc pages ({@cu.latex} is drawn as SVG at build time).
// Added to the pages with `javadoc --add-script cu-javadoc.js`; Viz.js is loaded from jsDelivr
// only when a page has a graph.
(function () {
  "use strict";

  function load(tag, attrs) {
    return new Promise(function (resolve, reject) {
      var el = document.createElement(tag);
      Object.keys(attrs).forEach(function (k) { el[k] = attrs[k]; });
      el.onload = resolve;
      el.onerror = reject;
      document.head.appendChild(el);
    });
  }

  function renderDot() {
    var nodes = document.querySelectorAll("pre.cu-dot");
    if (!nodes.length) return;
    load("script", { src: "https://cdn.jsdelivr.net/npm/@viz-js/viz@3/lib/viz-standalone.js" })
      .then(function () { return window.Viz.instance(); })
      .then(function (viz) {
        nodes.forEach(function (node) {
          try {
            var svg = viz.renderSVGElement(node.textContent);
            var figure = document.createElement("figure");
            figure.className = "cu-dot";
            figure.appendChild(svg);
            node.replaceWith(figure);
          } catch (e) {
            node.title = String(e);
            node.classList.add("cu-error");
          }
        });
      });
  }

  function start() {
    renderDot();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", start);
  } else {
    start();
  }
})();
