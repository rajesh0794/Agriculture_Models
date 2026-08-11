# Deployment Guide

## Recommended deployment

Deploy the complete `Crop-identification` project to a Python service such as Render or Railway. The backend serves the PWA frontend at the same origin, so no separate frontend deployment is required.

Set these environment variables on the hosting service:

- `OPENAI_API_KEY` (required)
- `PORT` (normally provided by the platform)
- `ALLOWED_ORIGINS` (only required if you host the frontend on a different domain)

Use these commands:

- Build: `pip install -r backend/requirements.txt`
- Start: `python backend/app.py`

## Separate Vercel frontend (optional)

1. Deploy the backend first and note its HTTPS URL.
2. In `frontend/index.html`, set the `content` of the `crop-api-url` meta tag to that URL.
3. Set the backend `ALLOWED_ORIGINS` to your Vercel site URL.
4. Deploy the `frontend` directory to Vercel.

Keep `OPENAI_API_KEY` exclusively on the backend. Never expose it in the frontend or commit it to the repository.
