# Hippo for Web

[Offline player](Hippo.html) · [Desktop preview](docs/desktop.png) · [Studio](docs/visualizer.png) · [DJ Mode](docs/decks.png) · [Sample clip](docs/sample.webm)

Open Hippo.html directly in Chrome or run `npm start` in this directory and visit [Hippo](http://127.0.0.1:5188). Use the same browser origin to retain local imports and likes. Clearing site data removes them.

## Development

- **src** holds the UI, audio logic, styles and browser fonts. Use the server to open the source version. It resolves shared assets and generates shaders.js in memory.
- **assets.js** reads the local UI and the sibling Shared/assets directory. The Android source is not needed to build the website.
- **pack.js** generates the portable Hippo.html with embedded media, artwork, shaders and font licenses. Run `npm run pack` after changes. Building and serving use Node.js built-ins.
- **docs** holds previews. **checks** holds browser tests. Temporary results go into build.

## Tests

Use Node.js 20 or newer and Chrome. Run `npm ci` in this directory to install Playwright Core. With the server running, run `npm test` for playback, library reordering and Studio controls. Run `npm run test:studio` for offline analysis, mixing and real-time clip export. The export test normally takes about 30 seconds. Set `SQUARE=1` to test 30-second square clips.

## Player

Select a row to play. Drag it to change the manual order, or focus a row and press Alt + Up or Down. On touch screens drag the track number. Choose Overdrive to try video PiP. Drag an audio scene to rotate it. Immersive hides controls during playback. Escape exits.

## Studio

- **Visualizer** lets you save one scene preset with color, density, speed, bass response and camera settings.
- **Music DNA** estimates tempo, key, loudness, bass and mood from up to one minute of audio, processed locally.
- **DJ Mode** pauses the main player and provides two decks, estimated beat sync, cue, loop, bass and a crossfader.
- **Clips** records 15 or 30 seconds with audio in portrait or square format. Keep the tab visible until the download is ready.
