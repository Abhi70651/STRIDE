# STRIDE outdoor GPS testing checklist

Automated tests cover the maths (Haversine, filtering, pace, splits, timer, state machine) and
Room persistence with simulated GPS. They cannot prove real-world GPS accuracy: that needs the
checks below on a physical phone, outdoors.

## Before you go

- [ ] Install the debug APK and open STRIDE once.
- [ ] Phone settings → Location **on**, "Use precise location" **on** for STRIDE (asked on first start).
- [ ] Allow notifications when asked (Android 13+), so the workout notification is visible.
- [ ] Battery saver **off** for the first tests. On Xiaomi / Huawei / Samsung / OnePlus phones, set
      STRIDE's battery usage to "Unrestricted"/"No restrictions"; aggressive vendor battery
      managers can stop any background tracker.
- [ ] Know a reference distance: an athletics track (400 m on lane 1), or a route measured in a
      mapping tool.

## 1. Permissions and start (2 min, outdoors)

- [ ] Track tab → Running → Start. The precise-location explanation appears before the system dialog.
- [ ] Choose "Approximate": STRIDE explains why precise location is needed and does not start.
- [ ] Grant precise "While using the app": recording starts; banner says "Searching for GPS…"
      until the first good fix (normally 5–30 s outdoors).
- [ ] Notification shows "Running · 0.00 km" with Pause and Finish buttons.

## 2. Accuracy on a known distance (10–15 min)

- [ ] Run or walk 4 laps of a 400 m track in lane 1 (1.6 km), or a measured route.
- [ ] Expected: recorded distance within about **±3 %** of the reference in open sky. Note the
      result: ______ km for ______ km reference.
- [ ] Current pace shows `--:--` for the first few seconds, then a value that changes smoothly
      (not jumping by minutes between updates).
- [ ] Average pace ≈ total time / distance (moving time is used, so stops make it slightly faster).
- [ ] 1 km split appears in the summary with a plausible time.

## 3. Standing still (3 min)

- [ ] Start, then stand still for 3 minutes (phone in hand or pocket).
- [ ] Expected: distance stays below about **20 m**; current pace shows `--:--`; moving time
      stops increasing while elapsed time keeps running.

## 4. Pause / resume

- [ ] Pause from the screen, walk 100 m, resume. Distance must **not** include the paused 100 m,
      and the timer must not count the paused time.
- [ ] Pause and resume from the **notification** with the screen locked. Both work.

## 5. Screen locked / app in background (10 min)

- [ ] Start, lock the screen, run 1 km, unlock. Distance and route are complete with no
      straight-line gap in the route preview.
- [ ] Start, press Home, open another app (e.g. music) for 5 minutes, return via the
      notification. The live screen opens and recording never stopped.

## 6. Signal loss

- [ ] Walk through an underpass/tunnel or into a building for ~30 s. Banner says
      "GPS signal lost"; the timer keeps running. Back outside, distance resumes with no
      large spike (a straight line across the gap is expected).
- [ ] Switch Location off in quick settings during a workout: "Location is switched off" banner
      with a Location settings button. Switch it on: tracking continues.

## 7. Finish and save

- [ ] Finish → Save. The summary shows distance, duration, moving time, paces, speeds,
      elevation, splits (final partial split included) and the route.
- [ ] The notification disappears and the GPS icon in the status bar goes away within seconds.
- [ ] History, Home "recent workouts" and Progress show the workout; tapping it opens the summary.
- [ ] Finish from the **notification** while the app is closed, then open the app: Track shows
      "Workout saved · View summary".
- [ ] Discard works and leaves nothing in History.

## 8. Interrupted workout recovery

- [ ] Start a workout, record 1–2 min, then Settings → Apps → STRIDE → **Force stop**.
- [ ] Expected: recording stops (no automatic restart). Open STRIDE → Track shows
      "Unfinished workout". Open it: Resume or Finish works; data recorded before the force-stop
      (up to ~10 s before it) is kept.
- [ ] Reboot the phone mid-workout: same behaviour, no automatic restart after boot.

## 9. Other activities

- [ ] Walking, Hiking and Cycling each record one short session. Cycling at 25–40 km/h is not
      rejected as "GPS jumps"; walking slowly (~3 km/h) still accumulates distance.

## 10. Battery (optional, 1 hour)

- [ ] Note battery % before and after a 60-minute recording with the screen off. Typical GPS
      tracking uses roughly 5–10 % per hour; much more points to a problem worth reporting.

## What to report back

Device model and Android version, the distance comparison from step 2, the standing-still drift
from step 3, and any step that failed (screenshots of the live screen help).
