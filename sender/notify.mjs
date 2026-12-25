#!/usr/bin/env node
// notify: sends notices to the paired TV and phone. Keys live in ~/.config/notify/devices.json, readable only by you.
import { randomBytes, randomUUID } from 'node:crypto'
import { mkdirSync, readFileSync, realpathSync, renameSync, writeFileSync } from 'node:fs'
import { homedir, hostname, networkInterfaces } from 'node:os'
import { dirname, join } from 'node:path'
import { createInterface } from 'node:readline/promises'
import { setTimeout as sleep } from 'node:timers/promises'
import { fileURLToPath } from 'node:url'
import { pusher } from './fcm.mjs'
import { agree, cleanName, open, seal, sealNotice } from './protocol.mjs'

const HOME = process.env.NOTIFY_HOME ?? join(homedir(), '.config/notify')
const FILE = join(HOME, 'devices.json')
const PORT = 8765
const LEVELS = ['ok', 'info', 'warn', 'error']
const HELP = `notify pair [dirección]       vincula una tele o un celular que muestre la pantalla «Vincular»
notify send [opciones] texto  envía un aviso a todos los equipos vinculados
    --title T  --level ok|info|warn|error  --seconds N  --app NOMBRE
    --project CARPETA  --option OPCIÓN (repetible; un tabulador separa su descripción)
notify devices                lista los equipos vinculados
notify forget NOMBRE          olvida un equipo en esta PC`

export function load(file) {
  try {
    return JSON.parse(readFileSync(file, 'utf8'))
  } catch (error) {
    if (error.code !== 'ENOENT') throw new Error(`No se puede leer ${file}: ${error.message}`)
    return { id: randomBytes(8).toString('hex'), name: hostname(), devices: [] }
  }
}

export function save(file, state) {
  mkdirSync(dirname(file), { recursive: true, mode: 0o700 })
  const next = `${file}.${process.pid}.tmp`
  writeFileSync(next, JSON.stringify(state, null, 2) + '\n', { mode: 0o600 })
  renameSync(next, file)
}

/** Applies [change] to the newest saved state, so a slow command never undoes another one. */
function update(file, change) {
  const state = load(file)
  save(file, { ...state, devices: change(state.devices) })
}

export function parseArgs(args) {
  const out = {}, words = []
  for (let i = 0; i < args.length; i++) {
    if (args[i] === '--') { words.push(...args.slice(i + 1)); break }
    if (!args[i].startsWith('--')) { words.push(args[i]); continue }
    const name = args[i].slice(2), value = args[++i]
    if (!['title', 'level', 'seconds', 'app', 'project', 'option'].includes(name) || value === undefined) throw new Error(`Opción desconocida o sin valor: --${name}`)
    if (name === 'option') {
      const [label, ...rest] = value.split('\t').map(part => part.replace(/\s+/g, ' ').trim())
      const line = [label.slice(0, 80), rest.join(' ').trim()].filter(part => part !== '').join('\t')
      if (label !== '') out.options = out.options === undefined ? line : `${out.options}\n${line}`
    } else out[name] = name === 'seconds' ? Number(value) : value
  }
  if (out.level !== undefined && !LEVELS.includes(out.level)) throw new Error(`Nivel desconocido: ${out.level}. Usa ${LEVELS.join(', ')}.`)
  if (out.seconds !== undefined && !Number.isInteger(out.seconds)) throw new Error('--seconds necesita un número entero.')
  const text = words.join(' ').trim()
  if (text === '') throw new Error('Falta el texto del aviso.')
  return { ...out, text }
}

const address = host => (/:\d+$/.test(host) ? host : `${host}:${PORT}`)

async function post(host, path, body, timeout = 4_000) {
  const res = await fetch(`http://${address(host)}${path}`, { method: 'POST', body: JSON.stringify(body), signal: AbortSignal.timeout(timeout) })
  return { status: res.status, body: await res.json().catch(() => ({})) }
}

/** Every address that answers as Notify in the /24 networks around [near]. */
async function search(near) {
  const nets = [...new Set(near.map(h => h.replace(/:\d+$/, '')).filter(h => /^\d+\.\d+\.\d+\.\d+$/.test(h)).map(h => h.replace(/\.\d+$/, '')))]
  const hosts = nets.flatMap(n => Array.from({ length: 254 }, (_, i) => `${n}.${i + 1}`)), found = []
  for (let i = 0; i < hosts.length; i += 64) {
    await Promise.all(hosts.slice(i, i + 64).map(async host => {
      try {
        const res = await fetch(`http://${host}:${PORT}/health`, { signal: AbortSignal.timeout(1_500) })
        if ((await res.json()).app === 'tvnotify') found.push(host)
      } catch { /* nobody there */ }
    }))
  }
  return found
}

/** Pairs the device at [host]. [confirm] gets the six digits and resolves whether the person saw the same ones. */
export async function pair(file, host, confirm, { pollMs = 1_000 } = {}) {
  const state = load(file)
  if (state.devices.length === 0) save(file, state) // keeps this PC's id for every later pairing
  const ask = async (path, body) => {
    const answer = await post(host, path, body, 10_000)
    if (answer.status === 409) throw new Error('El equipo no está esperando. Abre «Vincular una PC» en Notify e intenta de nuevo.')
    if (answer.status !== 200 && answer.status !== 202) throw new Error(`El equipo rechazó la vinculación (${answer.status}).`)
    return answer
  }
  const agreed = await agree(async (path, body) => (await ask(path, body)).body, state.name)
  if (!(await confirm(agreed.code, agreed.deviceName))) throw new Error('No se vinculó. No se guardó nada.')
  const until = Date.now() + 120_000
  for (;;) {
    // A lost answer is asked for again: the device may already have stored this PC.
    const answer = await ask('/pair/finish', seal(agreed.key, 'pc', JSON.stringify({ id: state.id, name: state.name }))).catch(error => {
      if (error.name === 'TimeoutError' || error instanceof TypeError) return undefined
      throw error
    })
    if (answer?.status === 200) {
      const device = JSON.parse(open(agreed.key, 'device', answer.body))
      const saved = { id: device.id, name: cleanName(device.name), kind: device.kind, host, key: agreed.key.toString('base64url'), ...(device.token ? { token: device.token } : {}) }
      update(file, devices => [...devices.filter(d => d.id !== device.id), saved])
      return saved
    }
    if (Date.now() > until) throw new Error('Se acabó el tiempo. No se guardó nada.')
    await sleep(pollMs)
  }
}

/** Sends one notice to every device at the same time. One failing never delays or cancels another. */
export function sendAll(state, notice, { search: canSearch = true, find = search, moved = () => {}, push = pusher(() => JSON.parse(readFileSync(join(HOME, 'service-account.json'), 'utf8'))) } = {}) {
  const full = { id: randomUUID(), at: Date.now(), ...notice, title: (notice.title?.trim() || 'Aviso').slice(0, 200) }
  return Promise.all(state.devices.map(async device => {
    const key = Buffer.from(device.key, 'base64url')
    const body = sealNotice(key, state.id, full)
    if (device.kind === 'phone') {
      const error = device.token ? await push(device.token, body, full.level) : 'no tiene token: hay que vincularlo de nuevo'
      return { name: device.name, ok: error === undefined, error }
    }
    const receipt = answer => {
      try {
        return JSON.parse(open(key, 'device', answer)).id === full.id
      } catch {
        return false
      }
    }
    const attempt = async host => {
      const answer = await post(host, '/notify', body)
      if (answer.status === 200 && receipt(answer.body)) return { name: device.name, ok: true, host }
      if (answer.status === 200) return { name: device.name, ok: false, error: `en ${host} respondió otro equipo` }
      return { name: device.name, ok: false, error: answer.status === 403 ? 'rechazó el aviso: hay que vincularlo de nuevo' : `respondió ${answer.status}` }
    }
    try {
      return await attempt(device.host)
    } catch (error) {
      for (const host of canSearch ? await find([device.host]) : []) {
        const result = await attempt(host).catch(() => undefined)
        if (!result?.ok) continue
        try {
          moved(device, host)
        } catch (cause) {
          console.error(`No se pudo guardar la nueva dirección: ${cause.message}`)
        }
        return result
      }
      return { name: device.name, ok: false, error: `no responde en ${device.host} (${error.cause?.code ?? error.name})` }
    }
  }))
}

async function main([command, ...args]) {
  const state = load(FILE)
  if (command === 'pair') {
    let host = args[0]
    if (host === undefined) {
      const local = Object.values(networkInterfaces()).flat().filter(n => n.family === 'IPv4' && !n.internal).map(n => n.address)
      console.log('Buscando equipos en la red…')
      const found = await search([...state.devices.map(d => d.host), ...local])
      const fresh = found.filter(h => !state.devices.some(d => d.host === h)) // a TV that is already paired always answers
      const candidates = fresh.length > 0 ? fresh : found
      if (candidates.length !== 1) throw new Error(found.length ? `Hay varios: ${candidates.join(', ')}. Ejecuta: notify pair DIRECCIÓN` : 'No se encontró ninguno. Usa el comando que muestra la pantalla del equipo.')
      host = candidates[0]
    }
    const device = await pair(FILE, host, async (code, name) => {
      const input = createInterface({ input: process.stdin, output: process.stdout })
      console.log(`Equipo: ${name}`)
      const closed = new Promise(resolve => input.once('close', () => resolve('')))
      const answer = await Promise.race([input.question(`\n  ${code.slice(0, 3)} ${code.slice(3)}\n\n¿El equipo muestra el mismo número? (s/N) `), closed])
      input.close()
      const yes = /^s[ií]?$/i.test(answer.trim())
      if (yes) console.log('Confirma también en el equipo.')
      return yes
    })
    console.log(`Vinculado: ${device.name}`)
    return 0
  }
  if (command === 'send') {
    const notice = parseArgs(args)
    if (state.devices.length === 0) { console.error('No hay equipos vinculados. Ejecuta: notify pair'); return 3 }
    const results = await sendAll(state, notice, {
      moved: (device, host) => update(FILE, devices => devices.map(d => (d.id === device.id ? { ...d, host } : d))),
    })
    for (const r of results) console.log(r.ok ? `${r.name}: enviado` : `${r.name}: ${r.error}`)
    return results.some(r => r.ok) ? 0 : 1
  }
  if (command === 'devices') {
    console.log(state.devices.map(d => (d.kind === 'phone' ? `${d.name} (celular, por internet)` : `${d.name} (tele, ${d.host})`)).join('\n') || 'No hay equipos vinculados.')
    return 0
  }
  if (command === 'forget') {
    const left = state.devices.filter(d => d.name !== args.join(' ') && d.id !== args[0])
    if (left.length === state.devices.length) throw new Error('No hay ningún equipo con ese nombre. Mira: notify devices')
    update(FILE, devices => devices.filter(d => left.some(l => l.id === d.id)))
    console.log('Olvidado en esta PC. En el equipo, usa «Olvidar las PC vinculadas».')
    return 0
  }
  console.log(HELP)
  return command === undefined || command === '--help' || command === 'help' ? 0 : 2
}

if (process.argv[1] && realpathSync(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main(process.argv.slice(2)).then(code => { process.exitCode = code }, error => { console.error(error.message); process.exitCode = 2 })
}
