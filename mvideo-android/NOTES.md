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

## Downloads on real phones (1.0.2)
A single long GET for a whole video dies on mobile networks: the phone reported "Software caused
connection abort" for both 360p and 720p while the same URL downloaded fine from a build machine.
So Fetcher now pulls the file in 1 MB ranged chunks, each its own short request, keeps whatever
arrived and resumes from the byte count on disk, up to 12 resets. Verified: the chunked download of
a 3,298,778-byte YouTube video is byte-identical (sha256) to the old single-request download, and a
download forced to die mid-transfer resumes to the same sha256. Downloads also send
Accept-Encoding: identity (Android's stack adds gzip on its own and googlevideo URLs carry gir=yes)
and a youtube.com Referer. If a leg still fails, MainActivity asks the site for a fresh stream URL
and tries once more, then the error line names the stage, the bytes reached, the last HTTP code and
the exception class, so a phone report says where it died.

## Name and icon (1.0.3)
The app is M Tube now (his word, and his icon). The package id stays com.mdibrahim.mvideo and the
tag prefix stays mvideo-android-v so it installs over the old builds and keeps updating. Visible
renames: launcher label, in-app title, the install-permission toast, the Instagram message, and the
Movies folder (new downloads land in Movies/M Tube; videos from the M Video builds stay in
Movies/M Video).

Icon: his artwork cropped to the red rounded square (411,91)-(997,677) of the source image, alpha
taken from the black surround so his own rounded corners survive. Legacy mipmaps are that square at
48/72/96/144/192. The adaptive icon uses a foreground layer at 66% of the 108dp canvas with the
square's edge feathered into a flat #C5221D fill, because his layout puts "M tube" and "VIDEO
DOWNLOADER" close to the square's bottom edge and the adaptive mask only shows the middle 72dp:
at 88% the sub-line was clipped, at 66% nothing is. "M tube" stays legible down to about 96px; the
"VIDEO DOWNLOADER" line turns to mush below ~144px and at 48px the whole lockup is mush.

## Clear button (1.0.4)
He asked for a Clear button beside Paste that wipes the link so the next one can be pasted straight
away. The link row is now Paste / Clear / Check link, all right aligned; Clear is the same ghost
style as Paste. clearLink() empties the field, drops the resolved media, hides the result card and
its option rows, hides the download/stop buttons and the progress bar, clears the status line, and
puts the cursor back in the field. It does nothing while a resolve or a download is running.

## X links (1.0.5)
Two X facts, both checked from the build machine:
- A post that is sensitive or from a protected account comes back from cdn.syndication.twimg.com as
  {"__typename":"TweetTombstone"} for any client that is not signed in, with token=a and with the
  computed react-tweet token alike, and the public page HTML carries no media for it either. That is
  why a real video post was being reported as "no video in it".
- The free fxtwitter mirror (api.fxtwitter.com/status/<id>, no key) still resolves the media for
  those posts, so Sites.xGated() asks there when it sees a tombstone. This is a third party: only
  gated posts are sent to it, and the app still reads everything else straight from X.

Also in Sites.x: quoted-tweet videos are read when the post itself has none, photo-only posts get
their own message, animated GIFs (single mp4 variant) work, and duration comes from
video_info.duration_millis so X sizes are estimated.

Link forms verified with the app's own code: x.com, twitter.com, mobile.twitter.com, a bare
x.com/... without a scheme, and the ?a=...&s=19 and ?s=20&t=... tracking strings.

## Facebook links (1.0.6)
Facebook serves a different page per link form, and 1.0.5 only understood one of them. Sites.facebook()
now follows the link first (share links redirect to the real page, and Net.get keeps the final URL),
then reads whatever media addresses the page carries (hd_src / sd_src / playable_url /
playable_url_quality_hd / browser_native_hd_url / browser_native_sd_url / og:video), then falls back
to plugins/video.php?href=<final url> and then to video/embed?video_id=<id>. The id is taken from the
final URL (/videos/..., /reel/<id>, /watch/?v=, /video.php?v=) or from "video_id" in the page.

Verified live from the build machine: canonical /videos/<name>/<id>/, /watch/?v=<id> and
/reel/<id> all resolve to HD+SD and the HD file downloads (6,259,523 bytes, real mp4). NOT verified:
/share/r/<code> and fb.watch codes, because from 21:20 Facebook answered HTTP 400 to every
facebook.com HTML page from this machine (it had answered fine at 19:26), and fb.watch redirects to a
login loop here. The share form is expected to work on a phone because the redirect lands on
/reel/<id>/ which the embed route handles.

Messages now separate the cases: a login wall or checkpoint, "Video Unavailable", and a plain page
with no media each get their own sentence instead of "could not find a video".

## Header logo (1.0.6)
The header carries his tile as a 34dp logo left of the "M Tube" title, 10dp gap, Updates still on the
right; the header is 62dp tall. The logo is the M and its arrow cut from his artwork (the row gap
between the M and the "M tube" text is what the crop uses), padded to a square with the tile's own
red and rounded to the same corner feel. res/drawable-*/logo.png at 36/54/72/108/144px. The "M tube"
text is deliberately not in it: at 34dp it would be a smudge.

## Instagram (investigated 1.0.6, NOT added)
Tested 21:25 from the build machine on his reel and two other public reels (natgeo, fetchmycamera_):
- api/v1/oembed with x-ig-app-id:936619743392459 answers with title, author, thumbnail and media_id.
  That is the only anonymous endpoint that returns anything useful, and it has no video address.
- api/v1/media/<id>/info/ (the classic route) returns the 613 KB web app shell, not JSON.
- i.instagram.com api/v1 -> 403. ?__a=1&__d=dis -> 404. graphql/query with four doc_ids -> 403.
- /embed/captioned/ is a JS shell now: no video_url, no og:video, no JSON media.
- Free resolvers: ddinstagram and instafix do not resolve at all; cobalt's public API now demands a
  JWT or API key (error.api.auth.jwt.missing / .key.invalid). No keyless resolver found.
So Instagram video needs a logged-in session. The app keeps saying that instead of pretending.

## Not verified
No Android runtime here, so nothing has run on a phone: the UI, the MediaStore save, the
MediaMuxer merge and the installer handoff are all unproven on a device. The extraction code
was run end to end on the JVM against real links (see the table above).

## Facebook diagnostics and id recovery (1.0.7)
His phone still failed /share/r/18tfn2XfiQ/ on 1.0.6 with the generic "did not return a video".
The reader now does four things a plain fetch did not:
- follows a meta-refresh or script redirect inside the page (a browser follows those, an HTTP client does not)
- asks a second time with the phone user agent, because the mobile page sometimes carries the video
- digs a numeric id out of the page body, or out of the "next=" a login wall carries, which is where
  the canonical /reel/<id>/ address hides
- asks video/embed?video_id=<id>, which is the route that still works
Checked on the JVM: a share URL that redirects to a login wall with next=<reel url> now resolves HD+SD
and the HD file downloaded 5,959,761 bytes starting with ftypisom.
Also found: plugins/video.php answers "Video Unavailable" for every href now, including a known good
video id (218290650409748), so it is kept only as a fallback and no longer counted on.
The failure message now says which stage stopped: the page's HTTP code and kind (login wall, consent,
video unavailable, script shell, no video fields), the phone-agent pass, whether an id was found, and
what each embed answered. Still unverified on a phone: his own link.

## Automatic updates (1.0.8)
He was tired of the manual update dance, so the app now does the work: on every launch it asks GitHub
for the newest mvideo-android-v release, downloads the APK into the cache by itself (the Updates pill
shows the percentage), and checks the file before offering it (right package, versionCode higher than
the running one). When it checks out the pill turns red and says "Install update", and one dialog
appears; either one starts a PackageInstaller session.
Android 12+ is asked to skip its own confirmation with setRequireUserAction(USER_ACTION_NOT_REQUIRED).
That request needs INSTALL_PACKAGES, which a sideloaded app does not hold, so createSession is retried
without it and the system shows its "Do you want to update this app?" screen. Two taps, no silent
install: only privileged or device-owner installers get to skip the system screen.
No service, no polling loop, no wake locks: one check per launch on a short-lived thread.
Unverified on a device: the whole flow (no phone here). The session API, the receiver and the version
comparison compile and are wired, but the first real run is his.

## Network reality check (1.0.9)
His phone cannot reach cdn.syndication.twimg.com at all (15 s connect timeout, twice), so X now treats
that host as optional: 6 s timeout, and on any failure it goes straight to the mirrors
(api.fxtwitter.com, then api.fixupx.com, then api.vxtwitter.com) with 7 s timeouts. The failure line
now names every route and what it said. Verified on the JVM with his own post: syndication answered a
tombstone, fxtwitter resolved a 1126p mp4 in about a second.
Facebook: the 400 was never about the URL. curl and python with a plain User-Agent plus the browser
header set get a 302 to /reel/<id>, while desktop Java gets 400 with exactly the same headers, so
Facebook is refusing the TLS/client fingerprint, not the headers. Android's HttpsURLConnection runs on
BoringSSL, not desktop Java's stack, so the app now sends the full browser header set (Accept,
Accept-Language, Upgrade-Insecure-Requests, sec-ch-ua*, Sec-Fetch-*) and, when that still yields no
video id, loads the link once in a WebView (desktop agent, JavaScript on) purely to read the address
it lands on, then destroys it and clears its cookies. No sign-in, nothing typed, nothing kept.
All HTTP timeouts dropped from 15 s/25 s to 8 s/20 s per hop, with per-route overrides.
Still unverified on a device: whether Android's TLS gets past Facebook's check, and the WebView hop.

## X quality list (1.0.10)
The mirror route (the one his phone actually uses, since syndication is unreachable) now lists every mp4
variant as its own button, labelled WxH (size read from the file address, because the mirror leaves it
out of the JSON), biggest first, with an approximate size. His test post gives 720x1126, 480x750, 320x500.
Verified on the JVM against his post. Not verified on a phone: the button list rendering (existing
option list code, unchanged).

## Download stall and real sizes (1.0.11)
His phone stopped at 1-2 MB on an X file. From here the same file downloads fine (41,399,078 bytes, ranged
chunks, real mp4), so the cause is his network to video.twimg.com, not the file. Fetcher now: connect 10 s
/ read 15 s (was 20/30, so a dead link no longer looks frozen for minutes), halves the request size after
each drop down to 128 KB, and says what it is doing in the status line ("Connection dropped at 1 MB, retry
3/12 (SocketTimeoutException)"). Simulated drop at 1.5 MB on the JVM: resumed and finished.
Sizes in the X list are now read from the file (Range 0-0, Content-Range total, 4 s limit); no guess if
the host does not answer. His post: 74 MB and 39 MB (was 182/94 MB from bitrate x duration).
Unverified on a phone: whether his network lets the download finish.
