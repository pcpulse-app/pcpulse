import json, os, hashlib, urllib.request, urllib.error

TOK = open('/home/sandbox/.vault/github-pcpulse-release-token-5a6e43/password').read().strip()
REPO = 'pcpulse-app/pcpulse'
TAG = 'meedforzpeed-android-v1.0.12'
NAME = 'Meed for Zpeed v1.0.12'
HEAD = open('/tmp/head_mchase.txt').read().strip()
APK = os.path.expanduser('~/build/mchase/MeedForZpeed-1.0.12.apk')
ASSET = 'MeedForZpeed-1.0.12.apk'
BODY = """Meed for Zpeed 1.0.12

A top-down police chase game, made from the user's own HTML game, on the phone.

New in 1.0.12
- Daily missions. Three missions every day, a different mix each day, each one paying coins
  the moment it is done. They are drawn from: collect a set number of coins in one run, wreck
  a set number of police cars in one run, reach a set score in one run, survive a set time in
  one run, drive a set distance today, or collect a set number of coins today. Rewards run
  from 40 to 90 coins, harder targets pay more.
- Mission progress shows in a thin line at the bottom of the screen while driving, and in
  full behind a new "مهام اليوم" button on the start screen, with a bar and the exact count on
  each one. A finished mission is marked and paid on the spot, with a short toast and the coin
  sound. The day changes at midnight and progress is kept when the app is closed.
- Six new cars in the garage, built from his own car sprites by recolouring them, so the
  garage now runs from the free black sedan to a 9500 coin car: البنفسجي الشبح 4800,
  الليموني الصاروخ 5500, الوردي المتوحش 6300, الذهبي الملكي 7200, الأزرق الجليدي 8200,
  النيون الأخضر 9500. Each card shows its speed and handling, and they really do drive faster
  and steer quicker than the older cars. The ten cars already there are untouched.
- New end screen: the run's score large in the middle, the best score underneath with a clear
  note when it has been beaten and by how much is left when it has not, plus coins collected,
  police cars wrecked and the wallet. Buttons for play again, garage and back to the start
  screen. Built to fit a 360 pixel wide phone without scrolling.

New in 1.0.11

A top-down police chase game, made from the user's own HTML game, on the phone.

New in 1.0.11
- The player car has its own engine sound now, from his recording. It loops while he is
  driving and its pitch and level follow the car's speed, so it revs when he speeds up and
  settles when he slows instead of droning at one note. Nitro pushes it a little higher.
- The engine sits under the music, the music stays under the siren: engine about 5.5 dB below
  the music when slow and 3 dB below at top speed, siren about 5 dB above the music.
- The engine stops at game over and while paused, comes back where it left off on resume,
  starts from the top on a new run, and follows the sound button like everything else.

New in 1.0.10
- The police siren is now his own siren recording instead of the generated tone. It loops
  while a chase is on and stops when the chase is over. It is trimmed to whole sweep cycles
  with the join blended, so the loop has no gap and no click.
- The coin sound is his own chime as well, cut to 0.45 seconds. Quick pickups restart it
  instead of stacking on top of each other, so a handful of coins does not turn into noise.
- Levels: music at 26% of full, siren at 70%, coin at 50%, and the crash and nitro sounds
  raised so they still cut through both.
- The sound button stops the siren and the coin along with the music and the effects, and the
  pause button stops them too, both with a short fade instead of a cut.

New in 1.0.9
- Background music: three hype tracks that hand over to each other instead of stopping at
  the end of a track. One plays on the start screen and the same rotation carries on through
  the run: track 1, then 2, then 3, then back to 1, about 8 minutes 23 seconds before it comes
  round again. Every change is a crossfade, so there is never silence between tracks.
- The sound button controls the music too: tap it and everything goes quiet, tap again and the
  music carries on from the same second.
- Pausing the game pauses the music, and resuming continues from exactly where it stopped, so
  it never starts over.
- The siren and the crash, pickup and nitro sounds play over the music, and the siren is a
  little louder so it is heard through it.
- The two road buttons on the start screen are now in the order of the design: طريق ليل on the
  left and طريق نهار on the right.
- The update check now compares against the real version, so it no longer offers an update
  when the app is already up to date.

New in 1.0.8
- New start screen, built from the new design: his logo on a see-through red panel with the
  road showing through it, the description, and his own three buttons (start, garage, road)
  used as real buttons, unstretched and readable. Pick the road from two thumbnails: the
  chosen one bright, the other faded.
- About twice as many coins on the road: 74.7 coins a minute instead of 37, and 93 pickups a
  minute instead of 48. They still spread across all four lanes and never repeat the same
  lane twice in a row. Coin value per pickup and the nitro rate are unchanged.
- The car sits in the middle of the screen instead of low down, so his thumb does not cover
  it while steering. It is anchored at 50% of the play area height; everything spawns above
  it and the counters sit well clear of it.
- Pause button in the game, next to the sound button. Tap it and the whole run freezes: road,
  traffic, police, timers and score. Tap again and it carries on from exactly the same state.
  The button turns amber with a play sign while paused, and steering does not work while
  paused, not even a finger that was already on the screen.

Fixed in 1.0.7
- A parked van that was painted into the night road art, standing on the right pavement,
  is gone. Nothing on the pavement now looks like traffic: the sidewalk reads as empty
  pavement with its paving lines, and the streetlamp, trees and buildings are untouched.
- Every moving car is clamped to the painted asphalt on spawn and on every frame, so the
  player, the traffic and the police cannot end up on the sidewalk.
- Checked both roads (night city and day highway) over a long run: no car-shaped thing
  outside the asphalt in the art, and no moving car outside the lanes.

Included from 1.0.6
- The arrow buttons are gone. You drive with your finger: touch anywhere on the road and
  drag, and the car follows your finger sideways one to one, so it sits under your thumb.
  Slide your finger up to speed up, down to brake, lift to coast.
- The road scrolls the right way: the ground moves behind the car the way it does when
  you drive forward, instead of reading as driving backwards.
- Fewer civilian cars: about two on the road at a time instead of five, capped at five.
- The five wanted stars sit inside their box, spaced and drawn as one row.
- The speed counter has the label on its own line and a live number with the unit beside it.
- The red "a police patrol is chasing you" alert is gone (since 1.0.3).
- His road art is the road: a night city street, tiled and scrolling under the traffic,
  with a daytime highway as a second road you can pick on the start screen.
- Civilian traffic uses his four road cars (yellow, grey, white, purple).
- Garage: ten cars, his artwork, from a free black sedan up to a 4200-coin armoured car.
- Five coin upgrades: top speed, handling, nitro, coin magnet, coin value.
- Police escalate with the wanted level: white cruiser, blue and white car, black SUV,
  armoured ram truck, SWAT truck. Tougher ones take more hits and drive faster.
- Vibration on a crash; no ads, no account, works offline; progress saved on the phone.
- Auto-update check against this repo.

Not tested on a real phone yet."""

def api(m, u, body=None, raw=None, ctype=None, ok404=False):
    full = u if u.startswith('http') else 'https://api.github.com/repos/%s%s' % (REPO, u)
    data = raw if raw is not None else (None if body is None else json.dumps(body).encode())
    req = urllib.request.Request(full, method=m, data=data,
        headers={'Authorization': 'Bearer ' + TOK, 'Accept': 'application/vnd.github+json', 'User-Agent': 'meedforzpeed'})
    if ctype: req.add_header('Content-Type', ctype)
    try:
        r = urllib.request.urlopen(req, timeout=180)
        d = r.read()
        return json.loads(d) if d else {}
    except urllib.error.HTTPError as e:
        if ok404 and e.code == 404:
            return None
        print('HTTP', m, u, e.code, e.read()[:300]); raise

old = api('GET', '/releases/tags/' + TAG, ok404=True)
if old:
    api('DELETE', '/releases/%d' % old['id'])
    print('deleted old release')
ref = api('GET', '/git/refs/tags/' + TAG, ok404=True)
if ref:
    api('DELETE', '/git/refs/tags/' + TAG)
    print('deleted old tag')
api('POST', '/git/refs', {'ref': 'refs/tags/' + TAG, 'sha': HEAD})
rel = api('POST', '/releases', {'tag_name': TAG, 'name': NAME, 'body': BODY,
                                'draft': False, 'prerelease': False, 'make_latest': 'false'})
print('release id', rel.get('id'), 'make_latest:', rel.get('make_latest'))
print('html_url', rel.get('html_url'))
apk = open(APK, 'rb').read()
print('local bytes', len(apk), 'sha256', hashlib.sha256(apk).hexdigest())
a = api('POST', rel['upload_url'].split('{')[0] + '?name=' + ASSET, raw=apk, ctype='application/vnd.android.package-archive')
print('asset', a['name'], a['size'], a['browser_download_url'])
print('size matches:', a['size'] == len(apk))
got = urllib.request.urlopen(a['browser_download_url']).read()
print('served bytes', len(got), 'identical:', hashlib.sha256(got).hexdigest() == hashlib.sha256(apk).hexdigest())
latest = api('GET', '/releases/latest')
print('repo latest is still:', latest['tag_name'])
