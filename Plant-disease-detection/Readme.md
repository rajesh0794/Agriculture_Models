# Plant Disease Detection Assistant

A web application that diagnoses plant diseases, pests, nutrient deficiencies, and provides treatment recommendations using the OpenAI / OpenRouter API.

## Run locally

1. Install backend packages:
   ```powershell
   cd backend
   pip install -r requirements.txt
   ```
2. Set your API key:
   ```powershell
   $env:OPENAI_API_KEY="your-key"
   ```
3. Start the app:
   ```powershell
   python app.py
   ```
4. Open http://localhost:7861.

The Python server supplies both the API and the frontend. Do not put `OPENAI_API_KEY` or `OPENROUTER_API_KEY` in browser code or in a Vercel environment exposed to the client.

## Configuration

- `OPENROUTER_API_KEY` (required when utilizing the default OpenRouter endpoints)
- `OPENROUTER_VISION_MODEL` (optional, default: `openai/gpt-4o-mini`)
- `OPENROUTER_TEXT_MODEL` (optional, default: `openai/gpt-4o-mini`)
- `ALLOWED_ORIGINS` (comma-separated origins when hosting the frontend separately, defaults to port 7861)
- `PORT` (optional, default: `7861`)
