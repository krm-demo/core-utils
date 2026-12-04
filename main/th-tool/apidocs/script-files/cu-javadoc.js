// Renders the output of the {@cu.latex} and {@cu.dot} taglets in JavaDoc pages.
// Added to the pages with `javadoc --add-script cu-javadoc.js`; the libraries are loaded from jsDelivr
// only when a page has something to render.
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

  function renderLatex() {
    var nodes = document.querySelectorAll(".cu-latex");
    if (!nodes.length) return;
    var base = "https://cdn.jsdelivr.net/npm/katex@0.16/dist/";
    load("link", { rel: "stylesheet", href: base + "katex.min.css" });
    load("script", { src: base + "katex.min.js" }).then(function () {
      nodes.forEach(function (node) {
        try {
          window.katex.render(node.textContent, node, {
            displayMode: node.classList.contains("cu-latex-block"),
            throwOnError: false
          });
        } catch (e) {
          node.title = String(e);
        }
      });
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
    renderLatex();
    renderDot();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", start);
  } else {
    start();
  }
})();
