"""Corpus conversion and content. No network, no Gemini calls."""
import pytest

from app.rag.build import load_corpus
from app.rag.chunker import chunk_regulation_markdown
from scripts.fetch_regulation import to_markdown

HTML = """
<p class="oj-normal">A recital, before any article.</p>
<p class="oj-ti-art">Article&#160;1</p><p class="oj-sti-art">Synthetic title</p>
<p class="oj-normal">1.&#160;&#160;&#160;First <span>clause</span>:</p>
<table><tr><td><p class="oj-normal">(a)</p></td><td><p class="oj-normal">point a;</p>
  <table><tr><td><p class="oj-normal">(i)</p></td><td><p class="oj-normal">nested.</p></td></tr></table>
</td></tr></table>
<p class="oj-normal">2.&#160;&#160;&#160;Second clause.</p>
<p class="oj-ti-art">Article&#160;2</p><p class="oj-sti-art">Other title</p>
<p class="oj-normal">No numbered paragraphs.</p>
<div id="fnp_1"><p class="oj-normal">Done at Brussels.</p></div>
"""


def test_to_markdown_keeps_structure_and_drops_the_rest():
    chunks = chunk_regulation_markdown(to_markdown(HTML), "TEST")
    assert {c.citation: c.content for c in chunks} == {
        "TEST Art. 1 (1)": "Art. 1 - 1\nSynthetic title\n\nFirst clause:\n- (a) point a;\n  - (i) nested.",
        "TEST Art. 1 (2)": "Art. 1 - 2\nSynthetic title\n\nSecond clause.",
        "TEST Art. 2": "Art. 2\nOther title\n\nNo numbered paragraphs.",
    }


def test_to_markdown_rejects_unexpected_layout():
    with pytest.raises(ValueError):
        to_markdown("<p>Access denied</p>")


def test_rts_2024_1772_is_complete():
    chunks = {c.citation: c.content for c in load_corpus() if c.regulation == "RTS_2024_1772"}
    assert len(chunks) == 28
    assert {c.split("Art. ")[1].split()[0] for c in chunks} == {str(n) for n in range(1, 14)}
    assert "longer than 24 hours" in chunks["RTS_2024_1772 Art. 9 (3)"]
    assert "exceed 100 000 euro" in chunks["RTS_2024_1772 Art. 9 (6)"]
