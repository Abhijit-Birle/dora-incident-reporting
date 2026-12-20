"""Fake Gemini client and synthetic alerts only: no API calls."""
import json
from types import SimpleNamespace

import pytest

from app import extractor
from app.extractor import ExtractionError, extract_incident_from_text


@pytest.fixture
def gemini(monkeypatch):
    """Set ``fake.text`` to choose the model's answer; ``fake.call`` records the request."""
    fake = SimpleNamespace(text=None, call=None)

    def generate_content(**kwargs):
        fake.call = kwargs
        return SimpleNamespace(text=fake.text)

    client = SimpleNamespace(models=SimpleNamespace(generate_content=generate_content))
    monkeypatch.setattr(extractor, "get_client", lambda: client)
    return fake


def test_unstated_facts_stay_unknown(gemini, monkeypatch):
    monkeypatch.setattr(extractor.settings, "gemini_model", "configured-model")
    gemini.text = '{"title": "DB outage", "durationMinutes": 180}'

    proposal = extract_incident_from_text("synthetic alert")

    assert proposal.duration_minutes == 180
    unknown = proposal.model_dump(exclude={"title", "duration_minutes", "extraction_reasoning"})
    assert set(unknown.values()) == {None}
    assert gemini.call["model"] == "configured-model"


@pytest.mark.parametrize("text", [None, "", "not json"])
def test_unusable_answer_raises(gemini, text):
    gemini.text = text
    with pytest.raises(ExtractionError):
        extract_incident_from_text("synthetic alert")


@pytest.mark.parametrize("field, value", [
    ("affectedClientsCount", -5),
    ("durationMinutes", -1),
    ("economicImpactAmount", -0.01),
    ("affectedClientsPercentage", 140),
])
def test_impossible_value_is_rejected_by_name_without_leaking_it(gemini, field, value):
    gemini.text = json.dumps({"title": "secret-title", field: value})
    with pytest.raises(ExtractionError, match=field) as exc:
        extract_incident_from_text("synthetic alert")
    assert str(value) not in str(exc.value)
