"""API server for the Soil Health & Type Analysis Assistant."""

import base64
import io
import logging
import os
from pathlib import Path

from dotenv import load_dotenv
from fastapi import FastAPI, File, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.staticfiles import StaticFiles
from openai import APIConnectionError, APIStatusError, AuthenticationError, OpenAI, OpenAIError, RateLimitError
from PIL import Image, UnidentifiedImageError
from pydantic import BaseModel, Field

load_dotenv(Path(__file__).with_name(".env"))
VISION_MODEL = os.getenv("OPENROUTER_VISION_MODEL", "google/gemini-2.5-flash")
TEXT_MODEL = os.getenv("OPENROUTER_TEXT_MODEL", "google/gemini-2.5-flash")
MAX_IMAGE_BYTES = 10 * 1024 * 1024
FRONTEND_DIR = Path(__file__).resolve().parent.parent / "frontend"

logger = logging.getLogger(__name__)

app = FastAPI(title="Soil Health Analyzer API", version="1.0.0")
allowed_origins = [origin.strip() for origin in os.getenv(
    "ALLOWED_ORIGINS", "http://localhost:7862,http://127.0.0.1:7862"
).split(",") if origin.strip()]
app.add_middleware(CORSMiddleware, allow_origins=allowed_origins, allow_credentials=False,
                   allow_methods=["GET", "POST", "OPTIONS"], allow_headers=["Content-Type"])


class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=2_000)
    crop_context: str = Field(default="", max_length=8_000)


def get_client() -> OpenAI:
    api_key = os.getenv("OPENROUTER_API_KEY")
    if not api_key:
        raise HTTPException(503, "OPENROUTER_API_KEY is not configured on the server.")
    return OpenAI(api_key=api_key, base_url="https://openrouter.ai/api/v1")


def request_openai(**kwargs):
    """Call OpenAI and convert upstream failures into useful API responses."""
    try:
        return get_client().chat.completions.create(**kwargs)
    except HTTPException:
        raise
    except AuthenticationError as exc:
        logger.warning("OpenAI authentication failed: %s", exc)
        raise HTTPException(502, "OpenRouter rejected the server API key. Check OPENROUTER_API_KEY.") from exc
    except RateLimitError as exc:
        logger.warning("OpenAI rate limit reached: %s", exc)
        raise HTTPException(429, "OpenRouter rate limit or account quota reached. Try again later.") from exc
    except APIConnectionError as exc:
        logger.exception("Could not connect to OpenAI")
        raise HTTPException(503, "Could not connect to OpenRouter. Check the server internet connection.") from exc
    except APIStatusError as exc:
        logger.warning("OpenAI returned status %s: %s", exc.status_code, exc)
        raise HTTPException(502, "OpenRouter could not process the request. Please try again.") from exc
    except OpenAIError as exc:
        logger.exception("OpenAI request failed")
        raise HTTPException(502, "OpenRouter request failed. Check the server logs for details.") from exc


def normalise_image(image_bytes: bytes) -> str:
    if not image_bytes:
        raise HTTPException(400, "Please choose an image.")
    if len(image_bytes) > MAX_IMAGE_BYTES:
        raise HTTPException(413, "Image must be 10 MB or smaller.")
    try:
        with Image.open(io.BytesIO(image_bytes)) as image:
            image.verify()
        with Image.open(io.BytesIO(image_bytes)) as image:
            buffer = io.BytesIO()
            image.convert("RGB").save(buffer, format="JPEG", quality=90)
    except (UnidentifiedImageError, OSError, ValueError) as exc:
        raise HTTPException(400, "The uploaded file is not a valid image.") from exc
    return base64.b64encode(buffer.getvalue()).decode("ascii")


@app.get("/api/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


@app.post("/api/identify")
async def identify_soil(image: UploadFile = File(...)) -> dict[str, str]:
    if image.content_type and not image.content_type.startswith("image/"):
        raise HTTPException(400, "Please upload an image file.")
    image_base64 = normalise_image(await image.read())
    response = request_openai(
        model=VISION_MODEL,
        messages=[{"role": "user", "content": [
            {"type": "text", "text": "You are an expert soil health specialist and agricultural agronomist. Analyze this soil image and assess its health. Provide a breakdown of its visible structure (e.g. granular, blocky, platy), organic matter indicators (based on coloration and residues), compaction signs, and biological indicators. Provide a final Soil Health Rating (Excellent/Good/Fair/Poor), and detailed organic management recommendations (compost, mulching, cover crops) to improve fertility. If the image does not show soil or is unclear, say so plainly."},
            {"type": "image_url", "image_url": {"url": f"data:image/jpeg;base64,{image_base64}"}},
        ]}], max_tokens=600)
    result = response.choices[0].message.content
    if not result:
        raise HTTPException(502, "The AI service returned an empty response.")
    return {"result": result}


@app.post("/api/chat")
def chat(request: ChatRequest) -> dict[str, str]:
    context = request.crop_context or "No soil health analysis has been performed yet."
    response = request_openai(
        model=TEXT_MODEL,
        messages=[
            {"role": "system", "content": "You are a professional soil health and agricultural land advisor. Provide concise, cautious guidance on soil management, organic fertilizers, compost, cover crops, soil pH adjustments, and crop suitability based on the soil context. Suggest organic and sustainable practices first. Mention when professional laboratory soil testing is recommended."},
            {"role": "user", "content": f"Soil context:\n{context}\n\nQuestion:\n{request.message}"},
        ], max_tokens=800)
    result = response.choices[0].message.content
    if not result:
        raise HTTPException(502, "The AI service returned an empty response.")
    return {"reply": result}


if FRONTEND_DIR.is_dir():
    app.mount("/", StaticFiles(directory=FRONTEND_DIR, html=True), name="frontend")


if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=int(os.getenv("PORT", "7862")))
