"""Measure retrieval on the real corpus. Calls Gemini. Run: uv run python -m evals.retrieval

Build the index first: uv run python -m app.rag.build
"""
from app.rag.build import INDEX_PATH
from app.rag.index import _embed, load_index, search

R = "RTS_2024_1772 "

# question -> the clauses that answer it; any one of them counts as found
ANSWERABLE: dict[str, set[str]] = {
    "How many affected clients make an incident cross the threshold?": {"Art. 9 (1)"},
    "Is 12% of customers being unable to log in significant?": {"Art. 9 (1)"},
    "Payments failed for a share of our daily transactions. When does that count?": {"Art. 9 (1)"},
    "How long must an outage last before the downtime threshold is met?": {"Art. 9 (3)"},
    "From which moment do we start measuring how long the incident lasted?": {"Art. 3 (1)"},
    "How is service downtime measured?": {"Art. 3 (2)"},
    "What financial loss amount triggers the economic impact threshold?": {"Art. 9 (6)"},
    "Which costs do we include when calculating losses?": {"Art. 7 (1)"},
    "Can we count insurance premiums or routine maintenance as incident costs?": {"Art. 7 (2)"},
    "We do not know the exact losses yet. What should we report?": {"Art. 7 (3)"},
    "When is an incident classified as major?": {"Art. 8 (1)"},
    "The same small failure keeps happening every few weeks. Do we treat it as one incident?": {"Art. 8 (2)"},
    "A hacker got into our network but no data loss is confirmed. Does it matter?": {"Art. 9 (5)", "Art. 6"},
    "Customer records were altered by an attacker. Which data loss types apply?": {"Art. 5", "Art. 9 (5)"},
    "The outage was covered in the newspapers. Is that reputational impact?": {"Art. 2 (1)", "Art. 9 (2)"},
    "The incident hit customers in Germany and France. Is the geographic threshold met?": {"Art. 9 (4)", "Art. 4"},
    "What makes an affected service critical?": {"Art. 6"},
    "When is a cyber threat significant even if nothing has happened yet?": {"Art. 10"},
    "We cannot determine the exact number of affected clients. What do we do?": {"Art. 1 (5)", "Art. 9 (1)"},
    "Is information anonymised when authorities share incident details with each other?": {"Art. 12"},
}

# The corpus cannot answer these, so the right result is no hits.
OFF_TOPIC = [
    "What is the capital of France?",
    "How do I reset my email password?",
    "Write a Python function that sorts a list.",
    "What is the best recipe for pasta?",
    "Who won the football world cup in 2022?",
]
# Same domain, but answered by other regulations. Hardest to reject.
NEAR_MISS = [
    "Within how many hours must the initial notification be submitted to the authority?",
    "What must a contract with an ICT third-party service provider contain?",
    "How often must threat-led penetration testing be carried out?",
    "What is the maximum GDPR fine for a personal data breach?",
    "What are the capital requirements for credit risk?",
]


def main() -> None:
    index = load_index(INDEX_PATH)
    questions = [*ANSWERABLE, *OFF_TOPIC, *NEAR_MISS]
    vectors = dict(zip(questions, _embed(questions, "RETRIEVAL_QUERY"), strict=True))
    ranked = {q: search(v, index, top_k=len(index), min_score=-1.0) for q, v in vectors.items()}

    found: dict[str, float] = {}  # question -> score of its best-ranked correct clause in the top 4
    top1 = 0
    print("rank  score  best   question")
    for q, expected in ANSWERABLE.items():
        hits = ranked[q]
        rank = next(i for i, h in enumerate(hits, 1) if h.chunk.citation.removeprefix(R) in expected)
        top1 += rank == 1
        if rank <= 4:
            found[q] = hits[rank - 1].score
        print(f"{rank:>4}  {hits[rank - 1].score:.3f}  {hits[0].score:.3f}  {q}")
    print(f"\nrecall@1 {top1}/{len(ANSWERABLE)}   recall@4 {len(found)}/{len(ANSWERABLE)}\n")

    for name, group in (("off-topic", OFF_TOPIC), ("near-miss", NEAR_MISS)):
        for q in group:
            print(f"{name}  {ranked[q][0].score:.3f}  {q}")

    print("\nmin_score  answer kept  off-topic rejected  near-miss rejected")
    for cut in [x / 100 for x in range(50, 81, 2)]:
        kept = sum(s >= cut for s in found.values())
        off, near = (sum(ranked[q][0].score < cut for q in g) for g in (OFF_TOPIC, NEAR_MISS))
        print(f"{cut:>9.2f}  {kept:>8}/{len(ANSWERABLE)}  {off:>16}/{len(OFF_TOPIC)}  {near:>16}/{len(NEAR_MISS)}")


if __name__ == "__main__":
    main()
