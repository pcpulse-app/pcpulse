# M Recorder (Android)

Screen recorder, black and logo red, same family as M Recorder for Windows.
Designed by Mohamed Ibrahim (c) 2027.

## Layout
    AndroidManifest.xml
    build.sh                     aapt2 + javac + d8 + apksigner (JDK 17, build-tools 34), signed with the mclip key
    src/com/mdibrahim/mrecorder/
        MainActivity.java        the one screen: logo, record button, three options, recordings, footer
        RecorderService.java     foreground service that does the actual recording
        FilesProvider.java       serves the update APK, and recordings below Android 10
    res/                         theme, colours, Arabic strings, logo, adaptive launcher icon
    preview/render.py            draws the layout preview from the same colours and sizes as the code

## Recording
- Picture: MediaProjection into a VirtualDisplay, H.264 through a MediaCodec surface encoder, 30 fps,
  long side capped at 1080, bitrate about 6 Mbps per megapixel-second.
- Sound: Android cannot hand one encoder both the microphone and the app audio, so both are read as raw
  PCM here (AudioRecord with MIC, and AudioRecord with AudioPlaybackCaptureConfiguration for USAGE_MEDIA /
  GAME / UNKNOWN, Android 10+), mixed with their own volume gains, clipped, and encoded to AAC 48 kHz
  stereo at 128 kbps. Mono devices are up-mixed.
- Frames that arrive before both tracks are known are held and written once the muxer starts, so the file
  opens on the first keyframe.
- Output: Movies/M Recorder on Android 10+ through MediaStore (pending until finished), otherwise the same
  public folder. The app lists the last 12 with play, share and delete.
- The service is a foreground service of type mediaProjection, started before getMediaProjection (Android 14
  requires that order), with a notification that carries a stop action. Ending the screen share from the
  system UI finishes the file through MediaProjection.Callback.
- Screen size and orientation are fixed when recording starts; rotating the phone scales the picture into
  that frame instead of restarting the file.

## Update
Tags `mrecorder-android-v*` in pcpulse-app/pcpulse, asset MRecorder-Android-X.apk. The chip appears only
when a newer tag exists. versionCode, versionName and MainActivity.VERSION must move together.

## Build
    export KPW=$(cat ~/.vault/m-clipboard-apk-keystore-cad638/password)
    ./build.sh          -> MRecorder.apk

## Not verified
No Android runtime or phone in this workspace: the APK is checked by compiling, by aapt badging, by
inspecting the packaged resources, and by the layout preview render. Nothing here proves that MediaProjection,
the audio mix or the muxer behave on a real device.
