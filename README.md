# Som

A Windows desktop application for downloading authorized YouTube audio and converting it to MP3 using a Java Swing interface. Use it only for content you own or have permission to download.

## Audio pipeline

Som validates HTTPS video URLs, invokes yt-dlp to retrieve the best available audio stream, and stores the result in a temporary directory inside the selected destination. The original audio mode preserves the downloaded stream without transcoding. MP3 mode uses FFmpeg and libmp3lame at 320 kb/s. FFmpeg then decodes the entire output with strict error handling before the file is moved to its final location. Existing downloads are preserved with numbered filenames.

A high MP3 bitrate does not restore information already lost in the source or guarantee removal of audible defects. The original-stream mode avoids an additional lossy encoding step.

## Audio source selection and optional filtering

Version 3 adds a gentle spectral noise reduction option before MP3 encoding and an option to prefer an AAC/M4A audio stream when available. If no suitable AAC stream is available, the application falls back to its standard stereo source selection. The unfiltered MP3 mode remains available for comparison. Filtering can attenuate cymbals, reverberation and quiet musical details; it cannot guarantee removal of metallic artifacts or restore lost information. Original audio mode avoids transcoding.

## Architecture

| Component | Responsibility |
| --- | --- |
| `src/Som.java` | Swing interface, URL validation, background worker, download orchestration, audio verification and temporary-file cleanup |
| `Som.jar` | Compiled desktop application |
| `Preparar-Windows.cmd` | Installs Java 21 runtime, yt-dlp, FFmpeg and Deno through winget |
| `Abrir.cmd` | Launches the application |
| `LEIA-ME.txt` | Original Portuguese usage instructions |

The Java application uses ProcessBuilder with separate arguments rather than interpolating user input into shell commands. SwingWorker keeps download and conversion tasks off the event dispatch thread. Subprocess output is displayed in a bounded log. Failed or incomplete downloads are cleaned up rather than published as finished files.

## Run on Windows

1. Download the repository and extract it.
2. Run `Preparar-Windows.cmd` once to install dependencies.
3. Close the installer and launch `Abrir.cmd`.
4. Paste an authorized video URL, choose the output folder and select MP3 or original audio.

The default destination is Music/Som under the user's home directory.

## Build from source

Requires JDK 21.

```cmd
javac -encoding UTF-8 -d build src/Som.java
jar --create --file Som.jar --main-class Som -C build .
```

## Limitations

The application requires internet access, yt-dlp and FFmpeg for downloads. It does not implement its own audio codec or extractor. YouTube changes may require an updated yt-dlp version. Live streams, unavailable fragments and incomplete downloads are rejected or reported as failures. Source recording defects may remain in the output. No claim of lossless MP3 conversion is made.
