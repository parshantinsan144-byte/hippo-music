# Echoform video API

This small Node.js service keeps the YouTube Data API key on the server. The Android app must call this service's `/api/videos?q=...` endpoint; it must not contain the YouTube key.

## Start locally

1. Install Node.js 20 or newer.
2. Copy `.env.example` to `.env` and paste the new YouTube Data API key into `YOUTUBE_API_KEY`.
3. Run `node --env-file=.env server.js` from this folder.
4. The endpoint is `http://<computer-ip>:8787/api/videos?q=search+words`.

For use outside the local network, deploy this folder to a server with HTTPS. Set `YOUTUBE_API_KEY` and `PORT` as the host's environment variables; do not upload `.env` to GitHub.

The endpoint returns at most 10 videos and applies a basic per-IP search limit. It does not expose the Google key in responses. Add provider-side quota alerts and a stricter access control layer before making a public service.
