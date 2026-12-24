# Phase 2: pairing and the PC sender

Spec: `../specs/2026-12-24-notify-phone-and-brand-design.md`, sections Delivery, Envelope, Pairing and Credentials. TV only; the phone reuses the same code in phase 3. Executed inline, test first, one independent review at the end.

## Wire format

- Binary values travel as unpadded base64url. Public keys are uncompressed P-256 points (65 bytes).
- Envelope: `{"v":1,"from":ID,"nonce":12 bytes,"box":ciphertext+tag}`. AES-256-GCM, additional data `notify|1|ID`.
- Inside a notice: `id`, `at` (ms), `title`, `text`, `level`, `seconds`, `app`.
- `POST /pair/hello {name,pub}` returns `{name,pub,commit}`, with commit = SHA-256(`notify-commit` | device nonce | device pub | PC pub).
- `POST /pair/nonce {nonce}` returns `{nonce}`. The PC checks the commit.
- Code: first 8 bytes of SHA-256(`notify-code` | PC pub | device pub | PC nonce | device nonce), modulo 1000000.
- Key: HKDF-SHA256(secret = ECDH, salt = PC nonce | device nonce, info = `notify-key` | PC pub | device pub).
- `POST /pair/finish` carries an envelope from `pc` with `{id,name}`; 202 while the person has not confirmed on the device, then 200 with an envelope from `device` with `{id,name,kind}`.
- The answer to an accepted or repeated notice is an envelope from `device` with `{id}`: the PC's proof that the paired device took it.
- One attempt per open pairing screen. Two minutes in total.

## Tasks

- [x] 1. Crypto and protocol in Java and Node, with shared vectors
- [x] 2. `NoticeGate`: unknown sender, tampering, repeats, expiry, unsigned notices after the first pairing
- [x] 3. TV: pairing screen, storage, `/pair` routes, `NotifyReceiver` permission, `BannerService` not exported
- [x] 4. `sender/notify.mjs`: `pair`, `send`, `devices`, `forget`
- [x] 5. Claude Code plugin sends through the command
- [ ] 6. Independent review, install on the TV, pair with the user
