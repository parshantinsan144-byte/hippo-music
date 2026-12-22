# Echoform video API

This small Node.js service keeps the YouTube Data API key on the server. The Android app must call this service's `/api/videos?q=...` endpoint; it must not contain the YouTube key.

## Start locally

1. Install Node.js 20 or newer.
2. Create a local `.env` file in this folder with `YOUTUBE_API_KEY=your_key_here`. Keep this file private and out of Git.
3. Run `node --env-file=.env server.js` from this folder.
4. The endpoint is `http://<computer-ip>:8787/api/videos?q=search+words`.

For use outside the local network, deploy this folder to a server with HTTPS. Set `YOUTUBE_API_KEY` and `PORT` as the host's environment variables; do not upload `.env` to GitHub. The Android app calls the deployed service at `/api/videos?q=...`; the Google API key stays on the server.

The endpoint returns at most 10 videos and applies a basic per-IP search limit. It does not expose the Google key in responses. Add provider-side quota alerts and a stricter access control layer before making a public service.
