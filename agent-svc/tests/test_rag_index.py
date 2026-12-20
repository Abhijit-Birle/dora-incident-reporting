"""Synthetic vectors only: no Gemini calls."""
from app.rag.chunker import RegulatoryChunk, chunk_regulation_markdown
from app.rag.index import IndexedChunk, SearchHit, enforce_citations, search


def _ic(cid: str, citation: str, vec: list[float]) -> IndexedChunk:
    c = RegulatoryChunk(chunk_id=cid, regulation="TEST", article="Art. 1", citation=citation, content="synthetic")
    return IndexedChunk(chunk=c, vector=vec)


INDEX = [
    _ic("b", "TEST Art. 2", [1.0, 0.0]),
    _ic("a", "TEST Art. 1", [1.0, 0.0]),   # tie with "b"
    _ic("c", "TEST Art. 3", [0.0, 1.0]),   # orthogonal -> score 0
    _ic("z", "TEST Art. 9", [0.0, 0.0]),   # zero vector
]


def test_search_ranks_filters_and_tiebreaks():
    hits = search([1.0, 0.0], INDEX, top_k=4, min_score=0.5)
    assert [h.chunk.chunk_id for h in hits] == ["a", "b"]


def test_search_not_found_is_empty():
    assert search([-1.0, 0.0], INDEX) == []


def test_enforce_citations_flags_unbacked():
    hits = [SearchHit(chunk=INDEX[1].chunk, score=1.0)]
    assert enforce_citations("Per TEST Art. 1 this is major.", hits) == []
    assert enforce_citations("Per TEST Art. 1 and TEST Art. 7 ...", hits) == ["TEST Art. 7"]


def test_search_respects_top_k():
    assert [h.chunk.chunk_id for h in search([1.0, 0.0], INDEX, top_k=1)] == ["a"]


def test_enforce_citations_at_paragraph_level():
    # Built by the real chunker, so this breaks if its citation format drifts from the regex.
    md = "## Art. 4\n### 1\nsynthetic clause"
    [chunk] = chunk_regulation_markdown(md, "RTS_2024_1772")
    hits = [SearchHit(chunk=chunk, score=1.0)]

    assert enforce_citations("See RTS_2024_1772 Art. 4 (1).", hits) == []
    assert enforce_citations("See RTS_2024_1772 Art. 4(1).", hits) == []  # spacing ignored
    assert enforce_citations("See RTS_2024_1772 Art. 4.", hits) == []  # broader is fine
    assert enforce_citations("See RTS_2024_1772 Art. 4 (2).", hits) == ["RTS_2024_1772 Art. 4 (2)"]
    assert enforce_citations("See RTS_2024_1772 Art. 4 (1)(a).", hits) == ["RTS_2024_1772 Art. 4 (1)(a)"]
    assert enforce_citations("See DORA_2022_2554 Art. 4 (1).", hits) == ["DORA_2022_2554 Art. 4 (1)"]
