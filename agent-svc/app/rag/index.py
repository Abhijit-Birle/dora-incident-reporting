"""Regulatory RAG index: embed chunks, persist them, retrieve with mandatory citations."""
import json
import math
import re
from pathlib import Path

from google.genai import types
from pydantic import BaseModel

from app.gemini import get_client
from app.rag.chunker import RegulatoryChunk

EMBED_MODEL = "gemini-embedding-001"


def _embed(texts: list[str], task_type: str) -> list[list[float]]:
    """Embed a list of texts in batches of 100 using the configured Gemini embedding model.

    Args:
        texts: Texts to embed.
        task_type: Gemini task type (``"RETRIEVAL_DOCUMENT"`` for corpus chunks,
            ``"RETRIEVAL_QUERY"`` for search questions).

    Returns:
        Embedding vectors in the same order as ``texts``.
    """
    out: list[list[float]] = []
    for i in range(0, len(texts), 100):  # API batch limit
        resp = get_client().models.embed_content(
            model=EMBED_MODEL,
            contents=texts[i : i + 100],
            config=types.EmbedContentConfig(task_type=task_type),
        )
        out.extend(e.values for e in resp.embeddings)
    return out


class IndexedChunk(BaseModel):
    chunk: RegulatoryChunk
    vector: list[float]


class SearchHit(BaseModel):
    chunk: RegulatoryChunk
    score: float


# ponytail: in-memory list + JSON file, fine for a few hundred clauses; move to pgvector if corpus grows past ~10k.
def build_index(chunks: list[RegulatoryChunk]) -> list[IndexedChunk]:
    """Embed every regulatory chunk as a retrieval document and pair it with its vector.

    Args:
        chunks: Parsed regulatory clauses to index.

    Returns:
        List of ``IndexedChunk`` records preserving the input order.
    """
    vectors = _embed([c.content for c in chunks], "RETRIEVAL_DOCUMENT")
    return [IndexedChunk(chunk=c, vector=v) for c, v in zip(chunks, vectors, strict=True)]


def save_index(index: list[IndexedChunk], path: Path) -> None:
    """Serialize an in-memory index to disk as JSON.

    Args:
        index: Indexed regulatory chunks and their embedding vectors.
        path: Destination JSON file path.
    """
    path.write_text(json.dumps([ic.model_dump() for ic in index]))


def load_index(path: Path) -> list[IndexedChunk]:
    """Load and validate a persisted JSON index from disk.

    Args:
        path: Path to a JSON file created by ``save_index()``.

    Returns:
        Validated list of ``IndexedChunk`` records.
    """
    return [IndexedChunk.model_validate(d) for d in json.loads(path.read_text())]


def embed_query(question: str) -> list[float]:
    """Embed a single user or drafter question for asymmetric retrieval.

    Args:
        question: Natural-language query text.

    Returns:
        Query embedding vector generated with ``task_type="RETRIEVAL_QUERY"``.
    """
    return _embed([question], "RETRIEVAL_QUERY")[0]


def _cosine(a: list[float], b: list[float]) -> float:
    """Compute cosine similarity between two equal-length vectors.

    Args:
        a: First numeric vector.
        b: Second numeric vector.

    Returns:
        Similarity score in ``[-1.0, 1.0]``, or ``0.0`` if either vector has zero norm.

    Raises:
        ValueError: If ``a`` and ``b`` have different lengths (enforced by ``strict=True``).
    """
    norms = math.hypot(*a) * math.hypot(*b)
    if norms == 0:
        return 0.0
    return sum(x * y for x, y in zip(a, b, strict=True)) / norms


def search(
    query_vector: list[float],
    index: list[IndexedChunk],
    top_k: int = 4,
    min_score: float = 0.6,
) -> list[SearchHit]:
    """Return up to ``top_k`` hits by cosine similarity, best first, ties broken by ``chunk_id``.

    Pure function. Hits below ``min_score`` are dropped, so an empty list means "not found".

    Args:
        query_vector: Embedding vector for the query.
        index: In-memory list of indexed regulatory chunks.
        top_k: Maximum number of hits to return.
        min_score: Minimum cosine similarity required to include a hit.

    Returns:
        Sorted list of matching ``SearchHit`` records, at most ``top_k`` items.
    """
    # 0.6 sits between unrelated questions (best 0.56) and real answers (lowest 0.64) in
    # evals/retrieval.py. It cannot reject same-domain questions the corpus does not answer
    # (0.62-0.70), so the drafter must be able to say "not found". Re-run after corpus changes.
    hits = [SearchHit(chunk=ic.chunk, score=_cosine(query_vector, ic.vector)) for ic in index]
    hits = [h for h in hits if h.score >= min_score]
    hits.sort(key=lambda h: (-h.score, h.chunk.chunk_id))
    return hits[:top_k]


# "<regulation> Art. <number>" plus any "(1)(a)" suffixes. Matches the shape of a citation,
# not a list of known ones: an invented citation is by definition not on a known list.
_CITATION = re.compile(r"\b\w+ Art\.\s*\d+[a-z]?(?:\s*\(\w+\))*")


def _normalize(citation: str) -> str:
    """Strip all whitespace from a citation string for formatting-insensitive comparison.

    Args:
        citation: Raw citation text (e.g., ``"RTS_2024_1772 Art. 4 (1)"``).

    Returns:
        Whitespace-free citation key (e.g., ``"RTS_2024_1772Art.4(1)"``).
    """
    return re.sub(r"\s+", "", citation)


def enforce_citations(draft_text: str, hits: list[SearchHit]) -> list[str]:
    """Return every citation in ``draft_text`` not backed by a retrieved hit.

    Citing broader than what was retrieved is allowed (``"Art. 4"`` when ``"Art. 4 (1)"``
    was retrieved). Citing narrower or a sibling is not (``"Art. 4 (2)"``, or
    ``"Art. 4 (1)"`` when only ``"Art. 4"`` was).

    Checks that the cited source was retrieved, not that it supports the sentence citing it.
    Only sees the chunker's ``"<regulation> Art. N (p)"`` format; drafts must be told to use it.

    Args:
        draft_text: Generated draft text to scan for regulatory citations.
        hits: Retrieved ``SearchHit`` records that were supplied to the generator.

    Returns:
        De-duplicated list of unbacked citations in order of appearance; empty if all are backed.
    """
    backed: set[str] = set()
    for h in hits:
        backed.add(_normalize(h.chunk.citation))
        backed.add(_normalize(f"{h.chunk.regulation} {h.chunk.article}"))
    found = dict.fromkeys(_CITATION.findall(draft_text))  # de-duplicated, in order
    return [c for c in found if _normalize(c) not in backed]
