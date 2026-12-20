import re
from pydantic import BaseModel, Field


class RegulatoryChunk(BaseModel):
    """A single self-contained regulatory clause with mandatory citation metadata."""

    chunk_id: str = Field(description="Deterministic ID, e.g., 'RTS_2024_1772:Art_4:1'")
    regulation: str = Field(description="e.g., 'RTS_2024_1772' or 'DORA_2022_2554'")
    article: str = Field(description="e.g., 'Art. 4'")
    paragraph: str | None = Field(default=None, description="e.g., '1' or None")
    citation: str = Field(description="Human-readable citation, e.g., 'RTS 2024/1772 Art. 4(1)'")
    content: str = Field(description="Full text of the clause, prefixed with its Article/Paragraph context")


def _slugify_id(value: str) -> str:
    """Normalize heading text into an ID-safe token without spaces or colons.

    Args:
        value: Raw heading or regulation label.

    Returns:
        Alphanumeric/underscore identifier with leading and trailing underscores stripped.
    """
    return re.sub(r"[^a-zA-Z0-9]+", "_", value).strip("_")


def chunk_regulation_markdown(markdown_text: str, regulation: str) -> list[RegulatoryChunk]:
    """Parse structured regulatory markdown into article/paragraph-level chunks.

    Uses ``# `` headings as document boundaries, ``## `` as articles, and ``### `` as
    paragraphs, prefixing each chunk's body with its heading context so it stays
    self-contained when embedded.

    Args:
        markdown_text: Markdown source structured with ``##`` article and optional ``###``
            paragraph headings.
        regulation: Regulation identifier used in ``chunk_id`` and ``citation``
            (e.g., ``"RTS_2024_1772"``).

    Returns:
        Ordered list of ``RegulatoryChunk`` objects with deterministic IDs and citations.

    Raises:
        ValueError: If two sections resolve to the same ``chunk_id``.
    """
    chunks: list[RegulatoryChunk] = []
    seen_ids: set[str] = set()
    current_article: str | None = None
    current_paragraph: str | None = None
    buffer: list[str] = []

    def flush() -> None:
        """Emit buffered body lines as a ``RegulatoryChunk`` and clear the buffer.

        Skips empty text or lines encountered before any ``## `` article heading.

        Raises:
            ValueError: If the generated ``chunk_id`` has already been emitted.
        """
        text = "\n".join(buffer).strip()
        buffer.clear()
        if not text or not current_article:
            return

        reg_id = _slugify_id(regulation)
        art_id = _slugify_id(current_article)
        if current_paragraph:
            para_id = _slugify_id(current_paragraph)
            chunk_id = f"{reg_id}:{art_id}:{para_id}"
            citation = f"{regulation} {current_article} ({current_paragraph})"
            header = f"{current_article} - {current_paragraph}"
        else:
            chunk_id = f"{reg_id}:{art_id}"
            citation = f"{regulation} {current_article}"
            header = current_article

        if chunk_id in seen_ids:
            raise ValueError(f"Duplicate chunk_id generated: {chunk_id}")
        seen_ids.add(chunk_id)

        chunks.append(RegulatoryChunk(
            chunk_id=chunk_id,
            regulation=regulation,
            article=current_article,
            paragraph=current_paragraph,
            citation=citation,
            content=f"{header}\n{text}",
        ))

    for line in markdown_text.splitlines():
        if line.startswith("# "):
            flush()
            current_article = None
            current_paragraph = None
        elif line.startswith("## "):
            flush()
            current_article = line[3:].strip() or None
            current_paragraph = None
        elif line.startswith("### "):
            flush()
            current_paragraph = line[4:].strip() or None
        else:
            buffer.append(line)

    flush()

    return chunks
