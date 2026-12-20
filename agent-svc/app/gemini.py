"""Shared Gemini client."""
from functools import lru_cache

from google import genai

from app.config import settings


@lru_cache(maxsize=1)
def get_client() -> genai.Client:
    """Create the Gemini client on first use, so importing the app never needs an API key.

    Returns:
        Client using ``settings.gemini_api_key``, or the SDK's own environment lookup if unset.
    """
    return genai.Client(api_key=settings.gemini_api_key or None)
