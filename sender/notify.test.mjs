import { test } from 'node:test'
import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { mkdtempSync, readFileSync, rmSync, statSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { createECDH, randomBytes } from 'node:crypto'
import { load, pair, parseArgs, save, sendAll } from './notify.mjs'
import { commitment, derive, open, seal } from './protocol.mjs'

const home = t => {
  const dir = mkdtempSync(join(tmpdir(), 'notify-'))
  t.after(() => rmSync(dir, { recursive: true }))
  return join(dir, 'devices.json')
}
const serve = (t, answer) => new Promise(resolve => {
  const server = createServer((req, res) => {
    let body = ''
    req.on('data', d => (body += d)).on('end', () => {
      const answered = answer(req.url, body && JSON.parse(body))
      if (!answered) return req.socket.destroy()
      const [status, reply] = answered
      res.writeHead(status).end(JSON.stringify(reply))
    })
  }).listen(0, '127.0.0.1', () => resolve(`127.0.0.1:${server.address().port}`))
  t.after(() => server.close())
})
const key = Buffer.alloc(32, 5)
const ack = body => seal(key, 'device', JSON.stringify({ id: JSON.parse(open(key, 'pc1', body)).id }))
const device = (name, host) => ({ id: name, name, kind: 'tv', host, key: key.toString('base64url') })

test('one device failing does not stop the other', async t => {
  const got = []
  const host = await serve(t, (_, body) => (got.push(JSON.parse(open(key, 'pc1', body))), [200, ack(body)]))
  const state = { id: 'pc1', name: 'PC', devices: [device('a', host), device('b', '127.0.0.1:1')] }
  const results = await sendAll(state, { title: 'T', text: 'Ñ', level: 'warn' }, { search: false })
  assert.deepEqual(results.map(r => r.ok), [true, false])
  assert.equal(got[0].text, 'Ñ')
  assert.ok(got[0].id && got[0].at > 1e12)
})

test('a stranger that answers 200 has not taken the notice', async t => {
  const host = await serve(t, () => [200, { ok: true }])
  const [result] = await sendAll({ id: 'pc1', devices: [device('a', host)] }, { text: 'x' }, { search: false })
  assert.equal(result.ok, false)
})

test('failing to save a new address does not hide that the notice arrived', async t => {
  const host = await serve(t, (_, body) => [200, ack(body)])
  const [result] = await sendAll({ id: 'pc1', devices: [device('a', '127.0.0.1:1')] }, { text: 'x' }, { find: async () => [host], moved: () => { throw new Error('disk full') } })
  assert.equal(result.ok, true)
})

test('a device that refuses says to pair again', async t => {
  const host = await serve(t, () => [403, { ok: false, error: 'not paired' }])
  const [result] = await sendAll({ id: 'pc1', devices: [device('a', host)] }, { text: 'x' }, { search: false })
  assert.equal(result.ok, false)
  assert.match(result.error, /vincul/)
})

test('pairing stores the device only after both sides confirm', async t => {
  const file = home(t), ecdh = createECDH('prime256v1'), pub = ecdh.generateKeys(), nonce = randomBytes(16)
  let pcPub, agreed, polls = 0, dropped = false
  const host = await serve(t, (url, body) => {
    if (url === '/pair/finish' && !dropped) return (dropped = true), undefined
    if (url === '/pair/hello') {
      pcPub = Buffer.from(body.pub, 'base64url')
      return [200, { name: 'Tele\x1b[2J\x1b[H 123 456\n', pub: pub.toString('base64url'), commit: commitment(nonce, pub, pcPub).toString('base64url') }]
    }
    if (url === '/pair/nonce') {
      agreed = derive(ecdh.computeSecret(pcPub), pcPub, pub, Buffer.from(body.nonce, 'base64url'), nonce)
      return [200, { nonce: nonce.toString('base64url') }]
    }
    assert.match(JSON.parse(open(agreed.key, 'pc', body)).id, /^[0-9a-f]{16}$/)
    return ++polls < 2 ? [202, { waiting: true }] : [200, seal(agreed.key, 'device', JSON.stringify({ id: 'd1', name: 'Tele', kind: 'phone', token: 'tok' }))]
  })
  await assert.rejects(pair(file, host, async () => false, { pollMs: 5 }))
  assert.equal(load(file).devices.length, 0)
  let shown
  await pair(file, host, async (code, name) => {
    shown = name
    save(file, { ...load(file), devices: [device('meanwhile', 'h')] })
    return code === agreed.code
  }, { pollMs: 5 })
  assert.ok(!/\p{C}/u.test(shown))
  assert.ok(dropped)
  const [meanwhile, saved] = load(file).devices
  assert.equal(meanwhile.name, 'meanwhile')
  assert.deepEqual([saved.id, saved.host, saved.key, saved.token], ['d1', host, agreed.key.toString('base64url'), 'tok'])
  assert.equal(statSync(file).mode & 0o777, 0o600)
  assert.ok(!readFileSync(file, 'utf8').includes('undefined'))
})

test('pairing again replaces the device', t => {
  const file = home(t)
  save(file, { id: 'x', name: 'PC', devices: [device('a', 'h')] })
  assert.equal(load(file).devices[0].name, 'a')
})

test('arguments', () => {
  assert.deepEqual(parseArgs(['--title', 'T', '--level', 'ok', '--seconds', '8', 'hola', 'mundo']), { title: 'T', level: 'ok', seconds: 8, text: 'hola mundo' })
  assert.deepEqual(parseArgs(['--', '--title', 'x']), { text: '--title x' })
  assert.throws(() => parseArgs(['--level', 'rojo', 'x']))
  assert.throws(() => parseArgs(['--nope', 'x']))
  assert.throws(() => parseArgs([]))
})

test('a phone gets the sealed notice through Google, beside the TV', async t => {
  const host = await serve(t, (_, body) => [200, ack(body)])
  const pushed = []
  const phone = { ...device('Celular', '127.0.0.1:1'), kind: 'phone', token: 'tok' }
  const push = async (...args) => { pushed.push(args) }
  const results = await sendAll({ id: 'pc1', devices: [device('Tele', host), phone] }, { text: 'hola', level: 'warn', project: 'demo' }, { search: false, push })
  assert.deepEqual(results.map(r => [r.name, r.ok]), [['Tele', true], ['Celular', true]])
  const [token, envelope, level] = pushed[0]
  assert.deepEqual([token, level], ['tok', 'warn'])
  const notice = JSON.parse(open(key, 'pc1', envelope))
  assert.deepEqual([notice.text, notice.project], ['hola', 'demo'])
})

test('a phone that Google refuses does not stop the TV', async t => {
  const host = await serve(t, (_, body) => [200, ack(body)])
  const phone = { ...device('Celular', ''), kind: 'phone', token: 'tok' }
  const results = await sendAll({ id: 'pc1', devices: [phone, device('Tele', host)] }, { text: 'hola' }, { search: false, push: async () => 'hay que vincularlo de nuevo' })
  assert.deepEqual(results.map(r => r.ok), [false, true])
  assert.match(results[0].error, /vincularlo/)
})

test('project and options are parsed; an option cannot break the list', () => {
  const read = parseArgs(['--project', 'demo', '--option', 'Postgres\tYa se usa', '--option', 'SQL\nite', '--', 'hola'])
  assert.deepEqual(read, { project: 'demo', options: 'Postgres\tYa se usa\nSQL ite', text: 'hola' })
})
