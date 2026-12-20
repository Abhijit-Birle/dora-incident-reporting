"""Build the regulatory index from corpus/*.md. Run: uv run python -m app.rag.build"""
from pathlib import Path

from app.rag.chunker import RegulatoryChunk, chunk_regulation_markdown
from app.rag.index import build_index, save_index

CORPUS_DIR = Path(__file__).parents[2] / "corpus"
INDEX_PATH = CORPUS_DIR / "index.json"


def load_corpus() -> list[RegulatoryChunk]:
    """Chunk every regulation in the corpus; the file name is the regulation identifier.

    Returns:
        Chunks of all regulations, in file-name order.
    """
    return [
        chunk
        for path in sorted(CORPUS_DIR.glob("*.md"))
        for chunk in chunk_regulation_markdown(path.read_text(encoding="utf-8"), path.stem)
    ]


if __name__ == "__main__":
    index = build_index(load_corpus())
    save_index(index, INDEX_PATH)
    print(f"Indexed {len(index)} chunks to {INDEX_PATH}")
