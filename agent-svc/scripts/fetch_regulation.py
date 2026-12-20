"""Convert an EU regulation from its official HTML to the markdown the chunker reads.

Usage: uv run python -m scripts.fetch_regulation 32024R1772 RTS_2024_1772
Writes corpus/<regulation>.md. Articles only: recitals, annexes and footnotes are left out.
"""
import re
import sys
from datetime import date
from html.parser import HTMLParser
from pathlib import Path

import httpx

CORPUS_DIR = Path(__file__).parent.parent / "corpus"
SOURCE = "http://publications.europa.eu/resource/celex/{celex}"


class _Paragraphs(HTMLParser):
    """Collect (css class, table depth, text) for each <p>, stopping at the final provisions."""

    def __init__(self) -> None:
        super().__init__()
        self.items: list[tuple[str, int, str]] = []
        self._depth = 0
        self._class: str | None = None
        self._text: list[str] = []
        self._done = False

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        if a.get("id", "").startswith("fnp_"):
            self._done = True
        if tag == "table":
            self._depth += 1
        elif tag == "p":
            self._class, self._text = a.get("class", ""), []

    def handle_endtag(self, tag):
        if tag == "table":
            self._depth -= 1
        elif tag == "p" and self._class is not None:
            text = " ".join("".join(self._text).split())  # also turns no-break spaces into spaces
            if text and not self._done:
                self.items.append((self._class, self._depth, text))
            self._class = None

    def handle_data(self, data):
        if self._class is not None:
            self._text.append(data)


def to_markdown(html: str) -> str:
    """Convert Official Journal HTML to ``## Art. N`` / ``### n`` markdown, wording unchanged.

    The article title is repeated under each paragraph so every chunk carries its topic.

    Args:
        html: Official Journal (CONVEX) HTML of one regulation.

    Returns:
        Markdown body with one heading per article and numbered paragraph.

    Raises:
        ValueError: If no articles are found, which means the HTML layout is not the expected one.
    """
    parser = _Paragraphs()
    parser.feed(html)
    out: list[str] = []
    title, point, in_article = "", "", False
    title_pending = False
    for css, depth, text in parser.items:
        if css == "oj-ti-art":
            out.append(f"\n## Art. {text.removeprefix('Article').strip()}")
            in_article, title, point = True, "", ""
        elif css == "oj-sti-art":
            title, title_pending = text, True
        elif css == "oj-normal" and in_article:
            if re.fullmatch(r"\(\w+\)", text):  # "(a)" sits in its own table cell before its text
                point = text
                continue
            numbered = re.match(r"(\d+)\.\s+(.*)", text) if depth == 0 else None
            if numbered:
                out.append(f"\n### {numbered[1]}")
                text, title_pending = numbered[2], True
            if title_pending:
                out.append(f"{title}\n")
                title_pending = False
            out.append(f"{'  ' * (depth - 1)}- {point} {text}" if point else text)
            point = ""
    if not in_article:
        raise ValueError("No articles found: unexpected HTML layout")
    return "\n".join(out).strip() + "\n"


def main(celex: str, regulation: str) -> None:
    resp = httpx.get(
        SOURCE.format(celex=celex),
        headers={"Accept": "application/xhtml+xml", "Accept-Language": "eng"},
        follow_redirects=True,
        timeout=60,
    )
    resp.raise_for_status()
    header = (
        f"# {regulation}\n\n"
        f"Source: EUR-Lex, CELEX {celex}, retrieved {date.today()}. © European Union, CC BY 4.0.\n"
        "Reformatted by scripts/fetch_regulation.py: articles only, wording unchanged.\n"
        "Not the authentic text: only the Official Journal is.\n\n"
    )
    path = CORPUS_DIR / f"{regulation}.md"
    path.write_text(header + to_markdown(resp.text), encoding="utf-8")
    print(f"Wrote {path}")


if __name__ == "__main__":
    main(*sys.argv[1:3])
