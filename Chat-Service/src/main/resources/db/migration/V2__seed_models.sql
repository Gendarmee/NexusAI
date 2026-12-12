INSERT INTO models (id, name, description, provider, upstream_model, capabilities, context_length, multiplier, free, enabled, input_price_per_million, output_price_per_million, sort_order)
VALUES
    ('nexus/chat', 'Nexus Chat (mock)', 'Deterministic local demo model. Works without any API key.', 'MOCK', 'mock-chat', 'CHAT', 8192, 1.0, TRUE, TRUE, 0, 0, 0),
    ('nexus/chat-pro', 'Nexus Pro', 'GPT-4o mini via OpenRouter. Requires OPENROUTER_API_KEY.', 'OPENROUTER', 'openai/gpt-4o-mini', 'CHAT,VISION', 128000, 3.0, FALSE, TRUE, 0.15, 0.60, 10),
    ('nexus/chat-max', 'Nexus Max', 'Claude 3.5 Sonnet via OpenRouter. Requires OPENROUTER_API_KEY.', 'OPENROUTER', 'anthropic/claude-3.5-sonnet', 'CHAT,VISION', 200000, 10.0, FALSE, TRUE, 3.00, 15.00, 20),
    ('nexus/chat-openai', 'Nexus OpenAI', 'GPT-4o mini directly via OpenAI. Requires OPENAI_API_KEY.', 'OPENAI', 'gpt-4o-mini', 'CHAT,VISION', 128000, 3.0, FALSE, TRUE, 0.15, 0.60, 30),
    ('nexus/local', 'Nexus Local', 'Llama 3.2 1B via Ollama. Start the local-ai profile.', 'OLLAMA', 'llama3.2:1b', 'CHAT', 131072, 0.5, TRUE, TRUE, 0, 0, 40),
    ('nexus/whisper', 'Nexus Whisper (demo)', 'Mock speech recognition. Works without any API key.', 'MOCK', 'mock-whisper', 'STT', 0, 1.0, TRUE, TRUE, 0, 0, 50),
    ('nexus/whisper-local', 'Nexus Whisper (local)', 'Local faster-whisper speech recognition. Start the voice profile.', 'LOCAL_WHISPER', 'whisper-tiny', 'STT', 0, 1.0, TRUE, TRUE, 0, 0, 60),
    ('nexus/whisper-openai', 'Whisper (OpenAI)', 'OpenAI whisper-1 speech recognition. Requires OPENAI_API_KEY.', 'OPENAI', 'whisper-1', 'STT', 0, 2.0, FALSE, TRUE, 0, 0, 70),
    ('nexus/tts', 'Nexus Voice (demo)', 'Mock speech synthesis. Returns a playable WAV tone.', 'MOCK', 'mock-tts', 'TTS', 0, 1.0, TRUE, TRUE, 0, 0, 80),
    ('nexus/tts-local', 'Nexus Voice (local)', 'Local Piper/espeak speech synthesis. Start the voice profile.', 'LOCAL_TTS', 'piper', 'TTS', 0, 1.0, TRUE, TRUE, 0, 0, 90),
    ('nexus/tts-openai', 'OpenAI TTS', 'OpenAI tts-1 speech synthesis. Requires OPENAI_API_KEY.', 'OPENAI', 'tts-1', 'TTS', 0, 2.0, FALSE, TRUE, 0, 0, 100),
    ('nexus/embed', 'Nexus Embed (mock)', 'Deterministic local embeddings for demos and tests.', 'MOCK', 'mock-embed', 'EMBEDDINGS', 0, 0.0, TRUE, TRUE, 0, 0, 90),
    ('nexus/embed-openai', 'OpenAI Embeddings', 'text-embedding-3-small. Requires OPENAI_API_KEY.', 'OPENAI', 'text-embedding-3-small', 'EMBEDDINGS', 0, 1.0, FALSE, TRUE, 0.02, 0, 100),
    ('nexus/image', 'Nexus Image (mock)', 'Local placeholder image generator.', 'MOCK', 'mock-image', 'IMAGE', 0, 0.0, TRUE, TRUE, 0, 0, 110),
    ('nexus/image-openai', 'OpenAI Images', 'dall-e-3. Requires OPENAI_API_KEY.', 'OPENAI', 'dall-e-3', 'IMAGE', 0, 10.0, FALSE, TRUE, 0, 0, 120)
ON CONFLICT (id) DO NOTHING;
