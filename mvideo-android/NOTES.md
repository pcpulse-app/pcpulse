# M Video (Android)

Paste or share a video link, pick the quality, and it downloads to Movies/M Video.
No ads, no watermark, no account, no server of ours.

## Sites
| Site | Route | State |
|---|---|---|
| YouTube | NewPipeExtractor v0.27.1 | works; YouTube serves video and sound as two files, so they are downloaded and merged with MediaMuxer (MP4/H.264 + M4A/AAC) |
| X / Twitter | cdn.syndication.twimg.com/tweet-result | works; mp4 variants, no watermark |
| Facebook | facebook.com/video/embed?video_id= | works; hd_src / sd_src |
| TikTok | the video page's __UNIVERSAL_DATA_FOR_REHYDRATION__ json, then the clean playAddr | works. TikTok serves two page layouts (webapp.video-detail on desktop, webapp.reflow.video.detail on phones); the parser looks for itemInfo.itemStruct in any scope entry and retries with the phone agent. The video host refuses the file unless the request carries the ttwid cookies from the page and the same agent, so Net keeps a cookie jar |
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

## TikTok specifics (learned the hard way in 1.0.1)
- The page layout depends on the agent: webapp.video-detail (desktop) vs webapp.reflow.video.detail
  (phone). Both hold the item at itemInfo.itemStruct, so never key on the scope name.
- playAddr is the clean stream; downloadAddr has the TikTok logo burned in. Never use downloadAddr.
- The video CDN answers 403 "Access Denied" unless the request repeats the page's cookies
  (ttwid, tt_chain_token, tt_csrf_token) and the same User-Agent plus a tiktok.com referer.
  Net keeps one in-memory cookie jar for this, and every option remembers the agent that read it.

## Not verified
No Android runtime here, so nothing has run on a phone: the UI, the MediaStore save, the
MediaMuxer merge and the installer handoff are all unproven on a device. The extraction code
was run end to end on the JVM against real links (see the table above).
