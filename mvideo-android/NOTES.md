# M Video (Android)

Paste or share a video link, pick the quality, and it downloads to Movies/M Video.
No ads, no watermark, no account, no server of ours.

## Sites
| Site | Route | State |
|---|---|---|
| YouTube | NewPipeExtractor v0.27.1 | works; YouTube serves video and sound as two files, so they are downloaded and merged with MediaMuxer (MP4/H.264 + M4A/AAC) |
| X / Twitter | cdn.syndication.twimg.com/tweet-result | works; mp4 variants, no watermark |
| Facebook | facebook.com/video/embed?video_id= | works; hd_src / sd_src |
| TikTok | the video page's __UNIVERSAL_DATA_FOR_REHYDRATION__ json | extraction works; playAddr is the clean stream, downloadAddr has the logo burned in. The CDN refused the sandbox IP, so the download leg is untested |
| Instagram | none | does not work: anonymous routes are closed, it needs a login |

## Layout
    AndroidManifest.xml, build.sh, fetch-libs.sh
    src/com/mdibrahim/mvideo/
        MainActivity.java   UI, share-intent intake, download + save, updater
        Sites.java          one method per site, plus the dispatcher
        Net.java            HTTP helper (redirects, headers, byte formatting)
        Fetcher.java        one download with progress and cancel
        Muxer.java          MediaMuxer merge of an MP4 video track with an M4A audio track
        Updater.java        finds the newest release tagged mvideo-android-v* in pcpulse-app/pcpulse
        ApkProvider.java    serves the downloaded update to the installer
        NpDownloader.java   the extractor library's HTTP hook
    libs/  libs_clean/      third-party jars (see fetch-libs.sh for exact versions)

## Build
    ./fetch-libs.sh
    export KPW=$(cat ~/.vault/m-clipboard-apk-keystore-cad638/password)
    ./build.sh                      -> MVideo.apk

Signing key: ~/build/android/mclipboard.jks (alias mclip), the same key as the other apps.
Releases go to pcpulse-app/pcpulse with the tag prefix mvideo-android-v and make_latest false,
so the repo's latest stays PCPulse. The in-app updater lists releases and picks the newest
tag with that prefix instead of using /releases/latest.

## Not verified
No Android runtime here, so nothing has run on a phone: the UI, the MediaStore save, the
MediaMuxer merge and the installer handoff are all unproven on a device. The extraction code
was run end to end on the JVM against real links (see the table above).
