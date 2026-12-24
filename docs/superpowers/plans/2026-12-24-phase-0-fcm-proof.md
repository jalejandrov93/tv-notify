# Phase 0: FCM Overnight Proof Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Learn whether high priority FCM messages reach the owner's locked phone promptly through a whole night.

**Architecture:** A one-screen Android app records when each message arrives. A Node script on the PC sends pairs of messages, one high and one normal priority, on a fixed schedule. The normal ones are the control: if they arrive late and the high ones do not, the phone really was in Doze.

**Tech Stack:** Java 11, AGP 9.2.1, Gradle 9.4.1, `com.google.firebase:firebase-messaging:26.0.3`, Node 24 without packages.

**Spec:** `docs/superpowers/specs/2026-12-24-notify-phone-and-brand-design.md`, phase 0.

## Global Constraints

- Throwaway: everything lives in `~/Desarrollo/notify-proof/`, outside this public repository. No commits. Only the result goes back into the spec.
- Never print, log or copy the content of `~/.config/notify/service-account.json` or an access token.
- `applicationId` is `dev.alejandro.tvnotify`, `minSdk` 24, `targetSdk` 36, `compileSdk` 36.
- No google-services plugin: Gradle reads `~/.config/notify/google-services.json` and the app calls `FirebaseApp.initializeApp(Context, FirebaseOptions)`.
- Never install on the TV (`192.168.x.x:5555` is connected to adb): every adb command names the phone with `-s`.
- On-screen text is Spanish.

## Review Focus

- PC suspended overnight: a gap in sending must not look like a delivery delay. The delay is measured from the real send time inside each message.
- Phone charging: Doze does not start. The app records charging state with each arrival.
- Clocks out of step: each record also keeps `RemoteMessage.getSentTime()`, stamped by Google, to compare.
- Notifications refused: FCM may lower the priority. The screen says so and the record keeps `getPriority()` and `getOriginalPriority()`.
- Token replaced during the night: the screen always shows the current one, and the sender reports `UNREGISTERED` instead of retrying.

## Changes after the independent review

These replace the matching text below: 15 high messages over eight hours; normal controls go halfway between them from minute 90; overdue messages keep their spacing after a suspended PC; every attempt is logged and joined by `id` and `sentAt`; arrivals record `light` and `plugged` instead of `charging`.

---

### Task 1: Sender

**Files:**
- Create: `~/Desarrollo/notify-proof/sender/fcm.mjs`, `~/Desarrollo/notify-proof/sender/night.mjs`
- Test: `~/Desarrollo/notify-proof/sender/fcm.test.mjs`

**Interfaces:**
- Produces: `buildJwt(account, nowSeconds): string`, `buildMessage({token, id, priority, sentAt}): object`, `accessToken(account): Promise<string>`, `send(account, message, {validateOnly}): Promise<{ok, status, code}>`, `SCHEDULE_MINUTES: number[]`

- [ ] **Step 1: Write the failing tests**

```js
test('jwt is signed for the messaging scope and lasts one hour', () => {
  const [h, p, s] = buildJwt(account, 1000).split('.')
  const claims = JSON.parse(Buffer.from(p, 'base64url'))
  assert.equal(claims.scope, 'https://www.googleapis.com/auth/firebase.messaging')
  assert.equal(claims.iss, account.client_email)
  assert.equal(claims.exp - claims.iat, 3600)
  assert.ok(verify('RSA-SHA256', Buffer.from(`${h}.${p}`), publicKey, Buffer.from(s, 'base64url')))
})
test('message is data only, with string values and priority', () => {
  const m = buildMessage({ token: 't', id: 3, priority: 'high', sentAt: 1700000000000 })
  assert.deepEqual(m, { token: 't', data: { id: '3', want: 'high', sentAt: '1700000000000' }, android: { priority: 'HIGH', ttl: '86400s' } })
})
test('schedule covers eight hours', () => {
  assert.deepEqual(SCHEDULE_MINUTES, [1, 5, 20, 45, 90, 150, 220, 300, 390, 480])
})
```

The test key pair comes from `generateKeyPairSync`, never from the real account.

- [ ] **Step 2: Run** `node --test sender/` **and see it fail** because `fcm.mjs` does not exist.
- [ ] **Step 3: Implement `fcm.mjs`.** Token request: `POST https://oauth2.googleapis.com/token` with grant type `urn:ietf:params:oauth:grant-type:jwt-bearer`. Send: `POST https://fcm.googleapis.com/v1/projects/<project_id>/messages:send`. `code` is the FCM `errorCode` from the error details, or the HTTP status text.
- [ ] **Step 4: Implement `night.mjs`.** Reads the phone token from `~/.config/notify/proof-token`. `--once` sends one pair now; `--check` uses `validate_only`; no flag runs the schedule. At each point it sends the high message and then the normal one, with ids `n` and `n+100`, asks for a new access token when the old one is over 50 minutes old, retries a network failure 3 times, and appends `{id, priority, sentAt, ok, code}` to `sent.jsonl`. It stops at `UNREGISTERED`.
- [ ] **Step 5: Run** `node --test sender/`. Expected: 3 pass.

### Task 2: Phone app

**Files:**
- Create in `~/Desarrollo/notify-proof/app/`: the Gradle wrapper and settings copied from this repository, `build.gradle.kts`, `AndroidManifest.xml`, `ProofApp.java`, `ProofActivity.java`, `ProofPushService.java`, `Arrival.java`
- Test: `ArrivalTest.java`

**Interfaces:**
- Consumes: data keys `id`, `want`, `sentAt` from Task 1.
- Produces: `Arrival.toJson(): String`, one line per arrival in `files/arrivals.jsonl`, with keys `id`, `want`, `got`, `original`, `sentAt`, `fcmAt`, `arrivedAt`, `idle`, `charging`, `network`.

- [ ] **Step 1: Write the failing test**

```java
@Test public void jsonKeepsEveryField() {
    Arrival a = new Arrival(3, "high", "high", "high", 1000L, 1100L, 1500L, true, false, "wifi");
    assertEquals("{\"id\":3,\"want\":\"high\",\"got\":\"high\",\"original\":\"high\",\"sentAt\":1000,"
        + "\"fcmAt\":1100,\"arrivedAt\":1500,\"idle\":true,\"charging\":false,\"network\":\"wifi\"}", a.toJson());
}
```

- [ ] **Step 2: Run** `./gradlew testDebugUnitTest` **and see it fail** because `Arrival` does not exist.
- [ ] **Step 3: Implement `Arrival`** and run the test again. Expected: PASS.
- [ ] **Step 4: Implement the app.**
  - `ProofApp.onCreate()` initializes Firebase from `BuildConfig` fields `FCM_PROJECT`, `FCM_APP_ID`, `FCM_API_KEY` and `FCM_SENDER`.
  - `ProofPushService.onMessageReceived` writes the `Arrival` first and then posts a visible notification on a silent `IMPORTANCE_LOW` channel, so nobody is woken. `idle` is `PowerManager.isDeviceIdleMode()`.
  - `ProofActivity` shows the notification permission state, the number of arrivals and the last one, with three buttons: "Permitir avisos", "Compartir token" and "Compartir registro". Sharing uses `ACTION_SEND` with plain text.
- [ ] **Step 5: Run** `./gradlew assembleDebug`. Expected: BUILD SUCCESSFUL. Record the APK size with `ls -l`.

### Task 3: Daytime check

- [ ] **Step 1: Ask the owner** to install the APK on the phone, allow notifications and share the token. Save it in `~/.config/notify/proof-token`, mode 600.
- [ ] **Step 2: Run** `node sender/night.mjs --check`. Expected: `ok` for both. `SENDER_ID_MISMATCH` or `PERMISSION_DENIED` means project setup: fix it before going on.
- [ ] **Step 3: Run** `node sender/night.mjs --once` with the phone locked, first on Wi-Fi and then on mobile data. Expected: two notifications each time.

### Task 4: The night

- [ ] **Step 1: Tell the owner the conditions:** phone unplugged, still, screen off and not in airplane mode; PC on and not suspended.
- [ ] **Step 2: Start** `node sender/night.mjs` in the background when the owner says so.
- [ ] **Step 3: In the morning,** ask for "Compartir registro" and join it with `sent.jsonl` by id.
- [ ] **Step 4: Report one row per message** (sent, delay, idle, charging, network) and decide:

| Result | Decision |
| --- | --- |
| At least 5 high messages arrive with `idle` true, and every accepted high message arrives within 60 s | Pass: write the phase 1 plan |
| Every high message is prompt but fewer than 5 arrived with `idle` true | Inconclusive: repeat, or force idle over adb |
| Any high message is late or missing | Stop: look at maker battery settings and `got` against `original`, then revisit delivery with the owner |

- [ ] **Step 5: Write the result** into the spec under phase 0, without tokens or addresses. Ask the owner before deleting `~/Desarrollo/notify-proof/` and `proof-token`.
