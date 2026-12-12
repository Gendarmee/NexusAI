# NexusAI Voice Service

Local speech-to-text and text-to-speech sidecar.

- **STT**: [faster-whisper](https://github.com/SYSTRAN/faster-whisper), model from `WHISPER_MODEL` (`tiny` by default).
- **TTS**: `espeak-ng` (works offline, no model download). If you need higher quality, replace the
  `/speak` implementation with Piper and mount a voice model.
- Dependency pins are intentional: `av==13.1.0`, `huggingface-hub==0.30.2`, `requests==2.32.3`.
  Newer `av` removes `metadata_errors`, and newer `huggingface-hub` changes the download API used by
  faster-whisper 1.1.1.

Start it with the optional Compose profile and enable it in Chat Service:

```bash
docker compose --profile voice up -d voice-service
# in .env:
VOICE_ENABLED=true
```

The first transcription downloads the Whisper model into the `voice_models` volume.
