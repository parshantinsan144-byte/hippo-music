const http = require("node:http");

const apiKey = process.env.YOUTUBE_API_KEY?.trim();
const port = Number(process.env.PORT || 8787);
const windowMs = 60_000;
const requestLimit = 20;
const clients = new Map();

if (!apiKey) {
  console.error("Missing YOUTUBE_API_KEY. Put it in backend/.env before starting.");
  process.exit(1);
}

function send(res, status, body) {
  res.writeHead(status, {
    "content-type": "application/json; charset=utf-8",
    "cache-control": "no-store",
    "x-content-type-options": "nosniff",
  });
  res.end(JSON.stringify(body));
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, "http://localhost");
  if (req.method !== "GET" || url.pathname !== "/api/videos") {
    return send(res, 404, { error: "Not found" });
  }

  const query = (url.searchParams.get("q") || "").trim().slice(0, 120);
  if (!query) return send(res, 400, { error: "Search text is required" });

  const ip = req.socket.remoteAddress || "unknown";
  const now = Date.now();
  let client = clients.get(ip);
  if (!client || now - client.start >= windowMs) {
    client = { start: now, count: 0 };
    clients.set(ip, client);
  }
  if (++client.count > requestLimit) {
    res.setHeader("retry-after", "60");
    return send(res, 429, { error: "Too many searches. Try again shortly." });
  }

  try {
    const youtube = new URL("https://www.googleapis.com/youtube/v3/search");
    youtube.searchParams.set("part", "snippet");
    youtube.searchParams.set("type", "video");
    youtube.searchParams.set("maxResults", "10");
    youtube.searchParams.set("q", query);
    youtube.searchParams.set("key", apiKey);
    const response = await fetch(youtube, { signal: AbortSignal.timeout(12_000) });
    const data = await response.json();
    if (!response.ok) {
      console.error("YouTube API request failed with HTTP", response.status);
      return send(res, 502, { error: "YouTube search is temporarily unavailable" });
    }

    const videos = (data.items || []).flatMap((item) => {
      const id = item.id?.videoId;
      if (!/^[A-Za-z0-9_-]{11}$/.test(id || "")) return [];
      const snippet = item.snippet || {};
      return [{
        id,
        title: snippet.title || "Video",
        channel: snippet.channelTitle || "YouTube",
        thumbnail: snippet.thumbnails?.medium?.url || snippet.thumbnails?.default?.url || "",
      }];
    });
    return send(res, 200, { videos });
  } catch (error) {
    console.error("Video search failed:", error.message);
    return send(res, 502, { error: "Could not reach YouTube" });
  }
});

server.listen(port, "0.0.0.0", () => {
  console.log(`Echoform video API listening on port ${port}`);
});
