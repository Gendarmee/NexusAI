INSERT INTO plans (code, name, description, price_cents, currency, tokens, duration_days, features, active, sort_order)
VALUES
    ('FREE', 'Free', 'Start experimenting with NexusAI. Mock and local models included.',
     0, 'USD', 100000, 30,
     '["100 000 tokens per month","Mock and local models","Voice transcription demo","Community support"]',
     TRUE, 0),
    ('PRO', 'Pro', 'For everyday work with frontier models, voice and vision.',
     1900, 'USD', 5000000, 30,
     '["5 000 000 tokens per month","OpenRouter frontier models","Speech-to-text and text-to-speech","Image generation and embeddings","Usage analytics"]',
     TRUE, 10),
    ('ULTRA', 'Ultra', 'Maximum throughput for heavy agentic workloads.',
     7900, 'USD', 25000000, 30,
     '["25 000 000 tokens per month","Priority routing","All modalities","Higher rate limits","Priority support"]',
     TRUE, 20)
ON CONFLICT (code) DO NOTHING;
