# Echoform

Echoform is a music listening app for discovering and enjoying audio and video in one place. Its clean interface makes it easy to search, browse, and play your favorites.

## Features

- Search and play music with the existing audio player.
- Switch between Music and Video search.
- Browse YouTube video results with thumbnails, titles, and channel names.
- Play selected videos in the app using the YouTube embedded player.
- Includes a Node.js service for server-side YouTube video search.

## Get the Android app

Download the latest Android APK from [GitHub Releases](https://github.com/parshantinsan144-byte/hippo-music/releases). On your Android device, open the downloaded APK and follow the installation prompts. Android may ask you to allow installation from your browser or file manager.

## Video search service

The repository includes a Node.js service that searches YouTube through the YouTube Data API. It requires Node.js 20 or newer and a `YOUTUBE_API_KEY` environment variable. Setup and deployment details are in [the backend guide](backend/README.md). Keep the key private: do not commit `.env` files or publish API keys in the app or repository.

The service must be deployed and configured before an app can use its hosted endpoint. Add `YOUTUBE_API_KEY` as a private environment variable in your hosting provider.

## License

No license has been specified yet. All rights are reserved by the project owner unless a license is added to this repository.
