import os
import shutil
import subprocess
import tempfile
import threading
from pathlib import Path
from typing import Optional

from fastapi import FastAPI, File, Form, HTTPException, UploadFile
from fastapi.responses import Response
from pydantic import BaseModel, Field

WHISPER_MODEL = os.getenv("WHISPER_MODEL", "tiny")
WHISPER_DEVICE = os.getenv("WHISPER_DEVICE", "cpu")
WHISPER_COMPUTE_TYPE = os.getenv("WHISPER_COMPUTE_TYPE", "int8")
TTS_VOICE = os.getenv("TTS_VOICE", "en")
MAX_AUDIO_MB = int(os.getenv("MAX_AUDIO_MB", "25"))

app = FastAPI(title="NexusAI Voice Service", version="0.1.0")

_model = None
_model_lock = threading.Lock()


def get_model():
    global _model
    if _model is None:
        with _model_lock:
            if _model is None:
                from faster_whisper import WhisperModel

                _model = WhisperModel(
                    WHISPER_MODEL,
                    device=WHISPER_DEVICE,
                    compute_type=WHISPER_COMPUTE_TYPE,
                )
    return _model


class SpeakRequest(BaseModel):
    text: str = Field(min_length=1, max_length=4096)
    voice: Optional[str] = None
    format: Optional[str] = "wav"


@app.get("/health")
def health():
    return {
        "status": "ok",
        "stt_model": WHISPER_MODEL,
        "stt_loaded": _model is not None,
        "tts": "espeak-ng" if shutil.which("espeak-ng") else "unavailable",
        "tts_voice": TTS_VOICE,
    }


@app.get("/voices")
def voices():
    return {"voices": ["default", "en", "ru", "de", "fr", "es"]}


@app.post("/transcribe")
async def transcribe(
    file: UploadFile = File(...),
    model: Optional[str] = Form(None),
    language: Optional[str] = Form(None),
):
    data = await file.read()
    if not data:
        raise HTTPException(status_code=400, detail="Empty audio file")
    if len(data) > MAX_AUDIO_MB * 1024 * 1024:
        raise HTTPException(status_code=413, detail="Audio file is too large")

    suffix = Path(file.filename or "audio.webm").suffix or ".webm"
    with tempfile.NamedTemporaryFile(delete=False, suffix=suffix) as temp:
        temp.write(data)
        temp_path = temp.name

    try:
        selected_model = get_model()
        segments, info = selected_model.transcribe(
            temp_path,
            language=language or None,
            vad_filter=True,
            beam_size=5,
        )
        text = " ".join(segment.text.strip() for segment in segments).strip()
        return {
            "text": text,
            "language": info.language or (language or "unknown"),
            "duration": float(info.duration or 0.0),
            "model": model or WHISPER_MODEL,
        }
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"Transcription failed: {exc}") from exc
    finally:
        Path(temp_path).unlink(missing_ok=True)


@app.post("/speak")
def speak(request: SpeakRequest):
    if not shutil.which("espeak-ng"):
        raise HTTPException(status_code=503, detail="espeak-ng is not installed")

    voice = (request.voice or TTS_VOICE or "en").strip()
    if voice in {"default", "alloy", "echo", "fable", "onyx", "nova", "shimmer"}:
        voice = TTS_VOICE

    with tempfile.TemporaryDirectory() as directory:
        wav_path = Path(directory) / "speech.wav"
        subprocess.run(
            ["espeak-ng", "-v", voice, "-s", "165", "-w", str(wav_path), request.text],
            check=True,
            capture_output=True,
        )
        audio = wav_path.read_bytes()

        output_format = (request.format or "wav").lower()
        if output_format == "mp3" and shutil.which("ffmpeg"):
            mp3_path = Path(directory) / "speech.mp3"
            subprocess.run(
                ["ffmpeg", "-y", "-i", str(wav_path), str(mp3_path)],
                check=True,
                capture_output=True,
            )
            return Response(content=mp3_path.read_bytes(), media_type="audio/mpeg")

        return Response(content=audio, media_type="audio/wav")
