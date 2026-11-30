# YouTube Downloader Standalone

A standalone Java desktop application for downloading YouTube videos and audio using `yt-dlp` and `ffmpeg`. It provides both a Swing-based graphical interface and a command-line interface.

## Features

- Download YouTube videos and `youtu.be` links
- Choose among available output qualities:
  - Best available
  - 1080p
  - 720p
  - MP3 audio
- Download a complete video or a specific time range
- Enter crop times in `HH:MM:SS` format
- Select the destination directory with a GUI folder browser
- View live yt-dlp output, download progress, ETA, and ffmpeg processing status
- Cancel an active download
- Start, end, and elapsed-time validation
- Run as a desktop Swing application or from the command line
- Uses external `yt-dlp` and `ffmpeg` binaries already available on the system
- Uses a modern FlatLaf dark theme with card-style panels and polished controls

## Requirements

- macOS or another desktop operating system supported by Java Swing
- Java 17 or newer
- Gradle 8.14.3 or newer through the included Gradle Wrapper
- [`yt-dlp`](https://github.com/yt-dlp/yt-dlp)
- [`ffmpeg`](https://ffmpeg.org/)

### macOS installation

```bash
brew install yt-dlp ffmpeg
```

Verify both programs are available:

```bash
which yt-dlp
which ffmpeg
yt-dlp --version
ffmpeg -version
```

Restart IntelliJ IDEA or the application after changing the system `PATH`.

## Build

From the project directory:

```bash
./gradlew clean build
```

The build creates:

```text
build/libs/yt-downloader-standalone-1.0.0.jar
```

## Run the GUI

Run the application without command-line arguments:

```bash
java -jar build/libs/yt-downloader-standalone-1.0.0.jar
```

Or build and run it from your IDE by executing:

```text
com.vishalta.ytdownloader.YouTubeDownloaderApp
```

## GUI usage

1. Enter a YouTube or `youtu.be` URL.
2. Select a quality:
   - `best`
   - `1080p`
   - `720p`
   - `audio`
3. Choose the destination folder.
4. Optionally enter a crop range:
   - **Start Time:** `HH:MM:SS`
   - **End Time:** `HH:MM:SS`
5. Click **Download**.

Leave both crop fields blank to download the entire video. The start or end field may also be used alone:

- Start only: download from the specified time until the end
- End only: download from the beginning until the specified time
- Both specified: download only that range

Example range:

```text
Start Time: 00:01:30
End Time:   00:02:30
```

The output will contain approximately the requested one-minute segment.

## Command-line usage

```bash
java -jar build/libs/yt-downloader-standalone-1.0.0.jar <URL> [quality] [outputDir] [startTime] [endTime]
```

Download a complete video:

```bash
java -jar build/libs/yt-downloader-standalone-1.0.0.jar \
  "https://www.youtube.com/watch?v=VIDEO_ID" \
  best downloads
```

Download a 1080p section:

```bash
java -jar build/libs/yt-downloader-standalone-1.0.0.jar \
  "https://www.youtube.com/watch?v=VIDEO_ID" \
  1080p downloads 00:01:30 00:02:30
```

Download an MP3:

```bash
java -jar build/libs/yt-downloader-standalone-1.0.0.jar \
  "https://www.youtube.com/watch?v=VIDEO_ID" \
  audio downloads
```

Show usage:

```bash
java -jar build/libs/yt-downloader-standalone-1.0.0.jar --help
```

### CLI options

| Argument | Values | Default |
|---|---|---|
| `URL` | YouTube or `youtu.be` URL | Required |
| `quality` | `best`, `1080p`, `720p`, `audio` | `best` |
| `outputDir` | Destination directory | `downloads` |
| `startTime` | `HH:MM:SS` | Beginning |
| `endTime` | `HH:MM:SS` | Video end |

## How cropping works

When both crop fields are supplied, the application generates a yt-dlp range command similar to:

```bash
yt-dlp --download-sections "*90-150" --force-keyframes-at-cuts \
  --merge-output-format mp4 \
  -o "downloads/%(title)s [%(id)s].%(ext)s" \
  "https://www.youtube.com/watch?v=VIDEO_ID"
```

Cropping is performed by ffmpeg. When keyframe-accurate cropping is requested, ffmpeg may re-encode the segment. This can take longer than downloading the original media and depends heavily on:

- Video resolution and frame rate
- CPU or GPU encoding availability
- Requested crop duration
- Source format and codec
- `ffmpeg` encoding settings

The GUI currently represents ffmpeg processing as an indeterminate progress state because frame, speed, and encoded timestamp values are useful for status but do not always provide a reliable overall download percentage.

## ETA and elapsed time

The GUI displays estimated remaining time and elapsed time using output from yt-dlp and ffmpeg:

- **Network download ETA:** read directly from yt-dlp output when yt-dlp reports a percentage and ETA.
- **Crop ETA:** estimated from ffmpeg's encoded timestamp and processing speed.
- **Elapsed time:** measured from when Download is clicked until the process finishes or is cancelled.
- ETA values are estimates and can change as network or encoding speed changes.

During ffmpeg re-encoding, the GUI keeps a spinning or indeterminate progress state because a reliable overall percentage is not always available. The ETA label uses the requested crop duration and the current `speed` value to approximate the remaining wall-clock time.

## Output filenames

Downloaded files use:

```text
%(title)s [%(id)s].%(ext)s
```

For example:

```text
My Video [Upsz87wFVns].mp4
My Video [Upsz87wFVns].mp3
```

## Project structure

```text
src/main/java/com/vishalta/ytdownloader/
├── YouTubeDownloaderApp.java  # CLI entry point and yt-dlp command construction
├── DownloaderFrame.java       # Swing GUI and process lifecycle
├── AppConfig.java             # Externalized property/environment configuration
└── TimeUtils.java             # Shared timestamp and duration utilities

src/main/resources/
└── app.properties             # Default application configuration

build/                         # Generated JAR and build artifacts
downloads/                      # Default download location
```

## Author

**Vishal Tavande**  
GitHub: https://github.com/VishalTavande

## Configuration

Application defaults are maintained in:

```text
src/main/resources/app.properties
```

```properties
app.author=Vishal Tavande
app.name=YouTube Downloader Standalone
app.default-output-dir=downloads
app.default-quality=best
app.default-window-width=620
app.default-window-height=420
ytdlp.executable=yt-dlp
ffmpeg.executable=ffmpeg
```

Configuration precedence is:

1. Java system property
2. Environment variable
3. `app.properties`
4. Built-in fallback value

Environment variable names are uppercase versions of property keys with dots and hyphens replaced by underscores. For example:

```bash
export YTDLP_EXECUTABLE=/opt/homebrew/bin/yt-dlp
export APP_DEFAULT_OUTPUT_DIR=/Users/example/Downloads
export APP_DEFAULT_QUALITY=1080p
```

Override a property when launching the JAR:

```bash
java -Dytdlp.executable=/opt/homebrew/bin/yt-dlp \
  -Dapp.default-output-dir=/Users/example/Downloads \
  -jar build/libs/yt-downloader-standalone-1.0.0.jar
```

For a custom external-tool installation, absolute executable paths may be configured to avoid `PATH` lookup problems.

## URL validation

The application accepts HTTP and HTTPS links from:

- `youtube.com`
- `www.youtube.com`
- `m.youtube.com`
- `music.youtube.com`
- `youtu.be`

## Troubleshooting

### `Cannot run program "yt-dlp"`

Install yt-dlp and ensure it is on `PATH`:

```bash
brew install yt-dlp
which yt-dlp
```

Restart IntelliJ IDEA or the downloaded application after changing `PATH`.

### `ffmpeg` errors

Install ffmpeg:

```bash
brew install ffmpeg
which ffmpeg
```

### Full or cropped downloads fail with extraction errors

Update yt-dlp:

```bash
brew upgrade yt-dlp
```

YouTube regularly changes its extraction behavior, so using the latest yt-dlp release is recommended.

### ffmpeg processing is slow

The example output below is ffmpeg re-encoding progress, not network download progress:

```text
frame= 9147 fps= 14 q=31.0 size= 121856KiB time=00:02:32.41 speed=0.234x
```

The fields represent:

- `frame`: number of encoded frames
- `fps`: encoding frames per second
- `time`: encoded crop position
- `size`: generated output size
- `speed`: encoding speed relative to real time

A speed of `0.234x` means approximately 4.27 seconds of wall-clock processing is required for one second of video content.

## Development notes

- Java Swing updates GUI components on the EDT.
- Downloads execute in a `SwingWorker` background thread.
- Process stdout and stderr are merged and streamed into the log.
- `Process.destroyForcibly()` is used to stop cancelled downloads.
- The application requires external tools and does not bundle `yt-dlp` or `ffmpeg` in the JAR.

## Legal and responsible use

Only download material that you have permission to download. Respect YouTube terms of service, copyright, and local laws. This project is a downloader interface and does not bypass DRM or authentication restrictions.

## Close confirmation

- Confirm before closing while a download or ffmpeg operation is active
