#!/usr/bin/env python3
"""The links of the site (#270): every relative link, and every link to https://krm-demo.github.io/core-utils/,
of the HTML pages under the given folders must lead to a file of the site, and its #anchor to an id there.

    python3 -I .github/check-site-links.py [--inside] <site root> <folder> [<folder> ...]

The site root is the checkout of gh-pages (or build/site of scripts/site-local.sh); a folder is part of it, like
main or 21.64.1. A link to a folder counts when the folder has an index.html (GitHub Pages serves it). Links to other
sites are not followed. With --inside only the links into the given folders count (main-pages.yml checks /main/, while
the stable addresses and the catalog are written by pages.yml, which checks them). Prints every broken link with the
page it is on and exits with 1 when there is one.

It also checks the row of pages in the header: every page with the header of krm-demo.org (class krm-head) has the row
(class krm-pages) with exactly these names in this order: Gallery, Demo tests, Tests, Coverage, JavaDoc, Releases; the
current page in it is not a link, the others are (and lead to pages that exist, like every link).
"""
import html.parser
import os
import sys
import urllib.parse

SITE = "https://krm-demo.github.io/core-utils/"
ROW = ["Gallery", "Demo tests", "Tests", "Coverage", "JavaDoc", "Releases"]
SKIP = ("http://", "https://", "mailto:", "javascript:", "data:", "tel:", "{@docRoot}")


class Links(html.parser.HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.links = []
        self.ids = set()
        self.head = False      # the header of krm-demo.org
        self.row = None        # the names of its row of pages, a link or not: [("Tests", False), ...]
        self.in_row = False

    def handle_starttag(self, tag, attrs):
        classes = (dict(attrs).get("class") or "").split()
        if "krm-head" in classes:
            self.head = True
        if tag == "nav" and "krm-pages" in classes and self.row is None:
            self.row, self.in_row = [], True
        elif self.in_row and tag in ("a", "span"):
            self.row.append(["", tag == "a"])
        for name, value in attrs:
            if name in ("id", "name") and value:
                self.ids.add(value)
            if value and ((name == "href" and tag in ("a", "link", "area")) or (name == "src" and tag in ("img", "script", "iframe", "source"))):
                self.links.append(value.strip())

    def handle_endtag(self, tag):
        if tag == "nav":
            self.in_row = False

    def handle_data(self, data):
        if self.in_row and self.row:
            self.row[-1][0] += data


def parse(path, cache={}):
    if path not in cache:
        p = Links()
        with open(path, encoding="utf-8", errors="replace") as f:
            p.feed(f.read())
        cache[path] = p
    return cache[path]


def check(root, folders, inside=False):
    root = os.path.realpath(root)
    scope = [os.path.join(root, f) for f in folders]
    broken = []
    pages = 0
    for folder in folders:
        start = os.path.join(root, folder)
        walk = [(os.path.dirname(start), [], [os.path.basename(start)])] if os.path.isfile(start) else os.walk(start)
        for dirpath, _, files in walk:
            for name in files:
                if not name.endswith(".html"):
                    continue
                page = os.path.join(dirpath, name)
                pages += 1
                parsed = parse(page)
                if parsed.head:
                    names = [n.strip() for n, _ in parsed.row or []]
                    links = [is_link for _, is_link in parsed.row or []]
                    if parsed.row is None:
                        broken.append((page, "the row of pages", "missing in the header"))
                    elif names != ROW:
                        broken.append((page, "the row of pages", "is " + ", ".join(names)))
                    elif links.count(False) > 1:
                        broken.append((page, "the row of pages", "more than one current page"))
                for link in parsed.links:
                    if link.startswith(SITE):
                        base, rest = root, link[len(SITE):]
                    elif link.startswith("/core-utils/"):      # from the root of the host (404.html)
                        base, rest = root, link[len("/core-utils/"):]
                    elif link.startswith(SKIP) or link.startswith("//"):
                        continue
                    else:
                        base, rest = dirpath, link
                    parts = urllib.parse.urlsplit(rest)
                    if parts.scheme:
                        continue
                    path = urllib.parse.unquote(parts.path)
                    file = page if path == "" and base == dirpath else os.path.normpath(os.path.join(base, path))
                    if inside and not any(file == s or file.startswith(s + os.sep) for s in scope):
                        continue
                    if os.path.isdir(file):
                        file = os.path.join(file, "index.html")
                    if not os.path.realpath(file).startswith(root):
                        broken.append((page, link, "outside the site"))
                    elif not os.path.isfile(file):
                        broken.append((page, link, "no such file"))
                    elif parts.fragment and file.endswith(".html"):
                        fragment = urllib.parse.unquote(parts.fragment)
                        if fragment not in parse(file).ids:
                            broken.append((page, link, "no such anchor"))
    return pages, broken


def main():
    args = sys.argv[1:]
    inside = "--inside" in args
    args = [a for a in args if a != "--inside"]
    if len(args) < 2:
        print(__doc__)
        return 2
    root, folders = args[0], args[1:]
    pages, broken = check(root, folders, inside)
    for page, link, why in broken:
        print(f"{os.path.relpath(page, root)}: {link} ({why})")
    print(f"{pages} pages under {', '.join(folders)}: {len(broken)} broken links")
    return 1 if broken else 0


if __name__ == "__main__":
    sys.exit(main())
