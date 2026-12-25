import { test } from 'node:test'
import assert from 'node:assert/strict'
import { createECDH, randomBytes } from 'node:crypto'
import { readFileSync } from 'node:fs'
import { agree, commitment, derive, open, seal, sealNotice } from './protocol.mjs'

const key = Buffer.alloc(32, 7)
const vectors = JSON.parse(readFileSync(new URL('../app/src/test/resources/vectors.json', import.meta.url), 'utf8'))
const bytes = name => Buffer.from(vectors[name], 'base64url')

test('matches the shared vectors', () => {
  const sealed = seal(bytes('key'), vectors.from, vectors.plain, bytes('nonce'))
  assert.equal(sealed.box, vectors.box)
  const agreed = derive(bytes('secret'), bytes('pcPub'), bytes('devicePub'), bytes('pcNonce'), bytes('deviceNonce'))
  assert.equal(agreed.code, vectors.code)
  assert.equal(agreed.key.toString('base64url'), vectors.derivedKey)
  assert.equal(commitment(bytes('deviceNonce'), bytes('devicePub'), bytes('pcPub')).toString('base64url'), vectors.commit)
})

test('an altered envelope, another sender or another key never opens', () => {
  const sealed = seal(key, 'pc1', 'hola')
  assert.equal(open(key, 'pc1', sealed), 'hola')
  assert.throws(() => open(key, 'pc2', { ...sealed, from: 'pc2' }))
  assert.throws(() => open(Buffer.alloc(32, 8), 'pc1', sealed))
  assert.throws(() => open(key, 'pc1', { ...sealed, box: sealed.box.replace(/^./, c => (c === 'A' ? 'B' : 'A')) }))
})

const device = (tamper = {}) => {
  const ecdh = createECDH('prime256v1'), pub = ecdh.generateKeys(), nonce = randomBytes(16)
  const seen = {}
  return {
    seen,
    post: async (path, body) => {
      if (path === '/pair/hello') {
        seen.pub = Buffer.from(body.pub, 'base64url')
        return { name: 'Tele', pub: pub.toString('base64url'), commit: commitment(nonce, pub, seen.pub).toString('base64url') }
      }
      const answered = tamper.nonce ?? nonce
      Object.assign(seen, derive(ecdh.computeSecret(seen.pub), seen.pub, pub, Buffer.from(body.nonce, 'base64url'), answered))
      return { nonce: answered.toString('base64url') }
    },
  }
}

test('both sides agree on the code and the key', async () => {
  const tv = device()
  const pc = await agree(tv.post, 'PC')
  assert.match(pc.code, /^\d{6}$/)
  assert.equal(pc.code, tv.seen.code)
  assert.deepEqual(pc.key, tv.seen.key)
})

test('a device that changes its nonce after seeing ours is refused', async () => {
  await assert.rejects(agree(device({ nonce: randomBytes(16) }).post, 'PC'), /cancelled/)
})

test('a long text is shortened to fit, without broken characters', () => {
  const notice = { id: '1', at: 1, title: 'T', text: '👩‍💻ñ'.repeat(2000), level: 'ok' }
  const sealed = sealNotice(key, 'pc1', notice)
  assert.ok(JSON.stringify(sealed).length <= 3800)
  const { text } = JSON.parse(open(key, 'pc1', sealed))
  assert.ok(text.endsWith('…') && text.length > 1000)
  assert.equal(text.slice(0, -1).replaceAll('👩‍💻', '').replaceAll('ñ', ''), '')
  assert.equal(JSON.parse(open(key, 'pc1', sealNotice(key, 'pc1', { ...notice, text: 'corto' }))).text, 'corto')
})

test('a question loses its option descriptions before its text', () => {
  const notice = { id: '1', at: 1, title: 'T', text: 'x'.repeat(1500), level: 'warn', options: `A\t${'d'.repeat(900)}\nB\t${'e'.repeat(900)}` }
  const read = n => JSON.parse(open(key, 'pc1', sealNotice(key, 'pc1', n)))
  assert.equal(read({ ...notice, text: 'corto' }).options.includes('\t'), true)
  assert.deepEqual([read(notice).options, read(notice).text], ['A\nB', notice.text])
  const long = read({ ...notice, text: 'x'.repeat(9000) })
  assert.equal(long.options, 'A\nB')
  assert.ok(long.text.endsWith('…'))
})
