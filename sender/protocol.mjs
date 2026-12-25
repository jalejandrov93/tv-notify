// Notify's envelope and pairing. The Java side is Envelope.java and Pairing.java; both must match test vectors.
import { createCipheriv, createDecipheriv, createECDH, createHash, hkdfSync, randomBytes, timingSafeEqual } from 'node:crypto'

const b64 = bytes => Buffer.from(bytes).toString('base64url')
const raw = text => Buffer.from(String(text), 'base64url')
const sha256 = (...parts) => createHash('sha256').update(Buffer.concat(parts.map(p => Buffer.from(p)))).digest()

export function seal(key, from, plain, nonce = randomBytes(12)) {
  const cipher = createCipheriv('aes-256-gcm', key, nonce).setAAD(Buffer.from(`notify|1|${from}`))
  const box = Buffer.concat([cipher.update(plain, 'utf8'), cipher.final(), cipher.getAuthTag()])
  return { v: 1, from, nonce: b64(nonce), box: b64(box) }
}

/** The text inside [envelope]; throws unless it was sealed by [from] with [key]. */
export function open(key, from, envelope) {
  const box = raw(envelope?.box), nonce = raw(envelope?.nonce)
  if (envelope?.v !== 1 || envelope.from !== from || nonce.length !== 12 || box.length < 16) throw new Error('not an envelope')
  const decipher = createDecipheriv('aes-256-gcm', key, nonce).setAAD(Buffer.from(`notify|1|${from}`)).setAuthTag(box.subarray(-16))
  return Buffer.concat([decipher.update(box.subarray(0, -16)), decipher.final()]).toString('utf8')
}

export const commitment = (deviceNonce, devicePub, pcPub) => sha256('notify-commit', deviceNonce, devicePub, pcPub)

export function derive(secret, pcPub, devicePub, pcNonce, deviceNonce) {
  const number = sha256('notify-code', pcPub, devicePub, pcNonce, deviceNonce).readBigUInt64BE() % 1_000_000n
  const key = hkdfSync('sha256', secret, Buffer.concat([pcNonce, deviceNonce]), Buffer.concat([Buffer.from('notify-key'), pcPub, devicePub]), 32)
  return { key: Buffer.from(key), code: String(number).padStart(6, '0') }
}

export const cleanName = name => String(name ?? '').replace(/[\p{C}\p{Z}]+/gu, ' ').trim().slice(0, 40) || 'Equipo'

/** The PC's half of a pairing. [post] sends one message to the device and returns its answer. */
export async function agree(post, name) {
  const ecdh = createECDH('prime256v1')
  const pub = ecdh.generateKeys(), nonce = randomBytes(16)
  const hello = await post('/pair/hello', { name, pub: b64(pub) })
  const devicePub = raw(hello.pub), commit = raw(hello.commit)
  const answer = await post('/pair/nonce', { nonce: b64(nonce) })
  const deviceNonce = raw(answer.nonce)
  const expected = commitment(deviceNonce, devicePub, pub)
  if (deviceNonce.length !== 16 || commit.length !== 32 || !timingSafeEqual(commit, expected)) throw new Error('The device changed its answer. Someone may be in the middle: pairing cancelled.')
  // The name is not authenticated yet: no control characters, so it cannot repaint the terminal and fake the code.
  return { ...derive(ecdh.computeSecret(devicePub), pub, devicePub, nonce, deviceNonce), deviceName: cleanName(hello.name) }
}

/** Makes the sealed notice fit in [limit] bytes: option descriptions go first, then the end of the text. */
export function sealNotice(key, from, notice, limit = 3800) {
  const chars = [...new Intl.Segmenter('es').segment(notice.text)].map(s => s.segment)
  const attempt = n => seal(key, from, JSON.stringify({ ...notice, text: n === chars.length ? notice.text : chars.slice(0, n).join('').trimEnd() + '…' }))
  const fits = n => JSON.stringify(attempt(n)).length <= limit
  if (fits(chars.length)) return attempt(chars.length)
  if (notice.options?.includes('\t')) return sealNotice(key, from, { ...notice, options: notice.options.replace(/\t.*/g, '') }, limit)
  if (notice.options && !fits(0)) return sealNotice(key, from, { ...notice, options: undefined }, limit)
  let low = 0, high = chars.length
  while (low < high - 1) {
    const middle = (low + high) >> 1
    if (fits(middle)) low = middle
    else high = middle
  }
  return attempt(low)
}
