# Crop Identification Assistant

A web application that identifies crop images and provides practical farming guidance using the OpenAI API.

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
4. Open http://localhost:7860.

The Python server supplies both the API and the frontend. Do not put `OPENAI_API_KEY` in browser code or in a Vercel environment exposed to the client.

## Configuration

- `OPENAI_VISION_MODEL` (optional, default: `gpt-4o-mini`)
- `OPENAI_TEXT_MODEL` (optional, default: `gpt-4o-mini`)
- `ALLOWED_ORIGINS` (comma-separated origins when hosting the frontend separately)
- `PORT` (optional, default: `7860`)
