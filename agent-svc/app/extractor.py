"""Turn raw alert text into a validated, advisory ``IncidentProposal``."""
import logging

from google.genai import types
from pydantic import ValidationError

from app.config import settings
from app.gemini import get_client
from app.schemas.incident import IncidentProposal

logger = logging.getLogger(__name__)

# Bump on every wording change below; results are only comparable within one version.
PROMPT_VERSION = "extract-v2"
SYSTEM_INSTRUCTION = (
    "You are an expert financial IT compliance auditor specialized in EU DORA (Regulation 2022/2554) "
    "and RTS (EU 2024/1772). Analyze the incident alert text and extract quantitative operational metrics. "
    "Report only what the text states. If a value is missing or ambiguous, return null; never guess. "
    "For example, transaction attempts are not a client count. "
    "Provide clear reasoning in extraction_reasoning, including which values were not stated."
)


class ExtractionError(Exception):
    """The model returned no answer, or one that does not satisfy ``IncidentProposal``."""


def extract_incident_from_text(alert_text: str) -> IncidentProposal:
    """Extract incident facts from alert text using Gemini with schema-constrained output.

    Output is strictly an advisory proposal; classification and deadlines remain the
    responsibility of ``incident-svc``.

    Args:
        alert_text: Raw incident alert description to parse.

    Returns:
        Validated ``IncidentProposal``. Fields the alert does not state are ``None``.

    Raises:
        ExtractionError: If the response is empty (e.g. blocked) or fails validation.
    """
    response = get_client().models.generate_content(
        model=settings.gemini_model,
        contents=alert_text,
        config=types.GenerateContentConfig(
            system_instruction=SYSTEM_INSTRUCTION,
            response_mime_type="application/json",
            response_schema=IncidentProposal,
            temperature=0.1,
        ),
    )
    # Never log the alert or the answer: both may contain personal data.
    logger.info("extraction model=%s prompt_version=%s", settings.gemini_model, PROMPT_VERSION)

    if not response.text:
        raise ExtractionError("Model returned no content")
    try:
        # Not response.parsed: validating here tells us which field was wrong.
        return IncidentProposal.model_validate_json(response.text)
    except ValidationError as e:
        fields = sorted({".".join(map(str, err["loc"])) or "<root>" for err in e.errors()})
        # "from None": the original error repeats the rejected values, which may be personal data.
        raise ExtractionError(f"Model output failed validation on: {', '.join(fields)}") from None
