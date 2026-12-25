import { test } from 'node:test'
import assert from 'node:assert/strict'
import { generateKeyPairSync, verify } from 'node:crypto'
import { buildJwt, errorCode, message, pusher } from './fcm.mjs'

const { privateKey, publicKey } = generateKeyPairSync('rsa', { modulusLength: 2048 })
const account = { project_id: 'demo', client_email: 'sender@example.test', private_key: privateKey.export({ type: 'pkcs8', format: 'pem' }) }
const json = (status, body) => new Response(JSON.stringify(body), { status })

test('the login request is signed for messaging only and lasts one hour', () => {
  const [head, claims, signature] = buildJwt(account, 1000).split('.')
  const read = JSON.parse(Buffer.from(claims, 'base64url'))
  assert.equal(read.scope, 'https://www.googleapis.com/auth/firebase.messaging')
  assert.equal(read.exp - read.iat, 3600)
  assert.ok(verify('RSA-SHA256', Buffer.from(`${head}.${claims}`), publicKey, Buffer.from(signature, 'base64url')))
})

test('Google sees one sealed field; progress is quiet and short lived', () => {
  const urgent = message('tok', { v: 1 }, 'warn')
  assert.deepEqual(urgent, { token: 'tok', data: { e: '{"v":1}' }, android: { priority: 'HIGH', ttl: '604800s' } })
  assert.deepEqual(message('tok', {}, 'info').android, { priority: 'NORMAL', ttl: '3600s' })
})

test('one login serves every phone, and a busy Google is asked again', async () => {
  const urls = [], answers = [json(200, { access_token: 'bearer' }), json(503, {}), json(200, { name: 'x' }), json(200, { name: 'y' })]
  const push = pusher(() => account, { fetch: async url => (urls.push(String(url)), answers.shift()), waitMs: 1 })
  assert.equal(await push('a', {}, 'ok'), undefined)
  assert.equal(await push('b', {}, 'ok'), undefined)
  assert.equal(urls.filter(u => u.includes('oauth2')).length, 1)
  assert.equal(urls.filter(u => u.endsWith('/projects/demo/messages:send')).length, 3)
})

test('each refusal has its own explanation', async () => {
  const refused = async (status, body) => pusher(() => account, { fetch: async url => (String(url).includes('oauth2') ? json(200, { access_token: 'b' }) : json(status, body)), waitMs: 1 })('a', {}, 'ok')
  assert.match(await refused(404, { error: { details: [{ errorCode: 'UNREGISTERED' }] } }), /vincularlo de nuevo/)
  assert.match(await refused(403, { error: { status: 'PERMISSION_DENIED' } }), /PERMISSION_DENIED/)
  assert.equal(errorCode(502, undefined), 'HTTP 502')
  const missing = pusher(() => { throw Object.assign(new Error('no'), { code: 'ENOENT' }) })
  assert.match(await missing('a', {}, 'ok'), /sin configurar/)
  const offline = pusher(() => account, { fetch: async () => { throw new TypeError('fetch failed') }, waitMs: 1 })
  assert.match(await offline('a', {}, 'ok'), /sin conexión con Google/)
})
