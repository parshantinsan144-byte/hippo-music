import json
import re
from functools import partial
from urllib.parse import urlsplit
import requests
from yt_dlp import YoutubeDL
from yt_dlp.utils import DownloadError


def search_json(query):
    from ytmusicapi import YTMusic
    if not isinstance(query, str) or not 1 <= len(query.strip()) <= 120:
        raise ValueError("Search text must be 1 to 120 characters")
    with requests.Session() as session:
        session.request = partial(session.request, timeout=(6, 12))
        results = YTMusic(requests_session=session).search(query, filter="songs", limit=10)
    songs = []
    for item in results:
        video_id = item.get("videoId")
        if (not video_id or not item.get("title") or
                item.get("isAvailable", True) is False):
            continue
        artists = item.get("artists") or []
        thumbnails = item.get("thumbnails") or []
        songs.append({
            "id": video_id,
            "title": item.get("title") or "Untitled",
            "artist": ", ".join(a.get("name", "") for a in artists),
            "album": (item.get("album") or {}).get("name", "") if isinstance(item.get("album"), dict) else "",
            "image": thumbnails[-1].get("url", "") if thumbnails else "",
            "duration": item.get("duration_seconds") or 0,
        })
    return json.dumps(songs[:10], ensure_ascii=False)


def search_albums_json(query):
    from ytmusicapi import YTMusic
    if not isinstance(query, str) or not 1 <= len(query.strip()) <= 120:
        raise ValueError("Search text must be 1 to 120 characters")
    with requests.Session() as session:
        session.request = partial(session.request, timeout=(6, 12))
        results = YTMusic(requests_session=session).search(query, filter="albums", limit=10)
    albums = []
    for item in results:
        browse_id = item.get("browseId") or ""
        if not browse_id or not item.get("title"):
            continue
        artists = item.get("artists") or []
        thumbnails = item.get("thumbnails") or []
        albums.append({
            "id": browse_id,
            "title": item.get("title") or "Album",
            "artist": ", ".join(a.get("name", "") for a in artists if a.get("name")) or "Unknown Artist",
            "image": thumbnails[-1].get("url", "") if thumbnails else "",
            "year": str(item.get("year") or ""),
        })
    return json.dumps(albums[:10], ensure_ascii=False)


def album_tracks_json(browse_id):
    from ytmusicapi import YTMusic
    if not isinstance(browse_id, str) or not re.fullmatch(r"[A-Za-z0-9_-]{4,64}", browse_id):
        raise ValueError("Invalid album ID")
    with requests.Session() as session:
        session.request = partial(session.request, timeout=(6, 12))
        data = YTMusic(requests_session=session).get_album(browse_id)
    album_title = data.get("title") or "Album"
    album_artists = data.get("artists") or []
    album_artist = ", ".join(a.get("name", "") for a in album_artists if a.get("name")) or "Unknown Artist"
    album_thumbs = data.get("thumbnails") or []
    album_image = album_thumbs[-1].get("url", "") if album_thumbs else ""
    tracks = []
    for item in data.get("tracks") or []:
        video_id = item.get("videoId")
        if not video_id or not item.get("title") or item.get("isAvailable", True) is False:
            continue
        artists = item.get("artists") or album_artists
        thumbnails = item.get("thumbnails") or album_thumbs
        tracks.append({
            "id": video_id,
            "title": item.get("title") or "Untitled",
            "artist": ", ".join(a.get("name", "") for a in artists if a.get("name")) or album_artist,
            "album": album_title,
            "image": thumbnails[-1].get("url", "") if thumbnails else album_image,
            "duration": item.get("duration_seconds") or 0,
        })
    return json.dumps({
        "id": browse_id,
        "title": album_title,
        "artist": album_artist,
        "image": album_image,
        "year": str(data.get("year") or ""),
        "tracks": tracks,
    }, ensure_ascii=False)


def audio_url(video_id):
    if not isinstance(video_id, str) or not re.fullmatch(r"[A-Za-z0-9_-]{11}", video_id):
        raise ValueError("Invalid recording ID")
    options = {
        "format": "bestaudio[ext=m4a][protocol=https]/bestaudio[protocol=https]",
        "quiet": True,
        "no_warnings": True,
        "noplaylist": True,
        "cachedir": False,
        "socket_timeout": 12,
    }
    try:
        with YoutubeDL(options) as ydl:
            info = ydl.extract_info("https://music.youtube.com/watch?v=" + video_id,
                                    download=False)
    except DownloadError as error:
        raise RuntimeError("Audio unavailable") from error
    url = (info or {}).get("url") or ""
    parsed = urlsplit(url)
    if parsed.scheme == "https" and (parsed.hostname or "").endswith(".googlevideo.com"):
        return url
    raise RuntimeError("Audio unavailable")
