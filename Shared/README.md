# Shared files

Both builds use **assets**. Keep its filenames and folder structure stable.

- **assets/shaders** contains the original GLSL programs. Android reads these directly and Web bundles them using assets.js.
- **assets** also contains five MP3 demos, one MP4 demo, the cover atlas and both font licenses. Font binaries live in the platform folders.
- **tools/beats.py** regenerates the five instrumental demos using Python, NumPy and FFmpeg. Running this script overwrites the MP3 files. The MP4 is a separate asset.
- **docs** contains the logo source and cross-platform playback test notes.

After updating shared assets, rebuild Android and repack Web.
