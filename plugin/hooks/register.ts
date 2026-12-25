import type { Register } from 'claude-code'

/** One banner for the TV Notify app (dev.alejandro.tvnotify). */
export type Banner = {
  title?: string
  text: string
  level?: 'ok' | 'info' | 'warn' | 'error'
  seconds?: number
  /** Folder name of the session, never its path. */
  project?: string
  /** What the person can choose, one `label<TAB>description` each. Only paired devices get them. */
  options?: string[]
}

type Question = { question: string; header?: string; options?: { label: string; description?: string }[] }

/** How long a question may stay open before it goes to the devices: whoever is at the PC answers sooner. */
const QUESTION_WAIT_MS = 10_000

const LEVELS = ['ok', 'info', 'warn', 'error'] as const

/** Quotes one argument for the TV's shell, which receives adb's arguments joined by spaces. */
const quote = (s: string) => `'${s.replace(/'/g, `'\\''`)}'`

/** The `am broadcast` line the TV runs to show [banner]. */
export function broadcastCommand(banner: Banner): string {
  const parts = [
    'am broadcast -n dev.alejandro.tvnotify/.NotifyReceiver -a dev.alejandro.tvnotify.NOTIFY',
    '--es title', quote(banner.title?.trim() || 'Claude Code'),
    '--es text', quote(banner.text),
    '--es level', banner.level ?? 'info',
  ]
  if (banner.seconds !== undefined) parts.push('--ei seconds', String(Math.round(banner.seconds)))
  return parts.join(' ')
}

/** The JSON the app's LAN receiver takes on `POST /notify`, with the same defaults as the broadcast. */
export function lanBody(banner: Banner): string {
  return JSON.stringify({
    title: banner.title?.trim() || 'Claude Code',
    text: banner.text,
    level: banner.level ?? 'info',
    ...(banner.seconds !== undefined ? { seconds: Math.round(banner.seconds) } : {}),
  })
}

/** `/tv text` or `/tv title | text`. */
export function parseTvArgs(args: string): Banner | undefined {
  const raw = args.trim()
  if (raw === '') return undefined
  const bar = raw.indexOf('|')
  if (bar < 0) return { text: raw, level: 'info' }
  const title = raw.slice(0, bar).trim()
  const text = raw.slice(bar + 1).trim()
  return text === '' ? { text: title, level: 'info' } : { title, text, level: 'info' }
}

/** The notice for an open AskUserQuestion: the first question, its options, and how many more there are. */
export function questionBanner(questions: readonly Question[]): Banner | undefined {
  const [first, ...more] = questions
  if (first === undefined || typeof first.question !== 'string') return undefined
  const context = [
    first.question.length > 200 ? first.question : first.header,
    more.length === 1 ? 'Hay otra pregunta más.' : more.length > 1 ? `Hay ${more.length} preguntas más.` : undefined,
  ].filter(part => part !== undefined && part !== '')
  return {
    title: first.question,
    text: context.join('. ') || 'Claude espera tu respuesta',
    level: 'warn',
    options: (first.options ?? []).map(o => (o.description ? `${o.label}\t${o.description}` : o.label)),
  }
}

const folder = (path: string) => path.split(/[\\/]/).filter(part => part !== '').at(-1) ?? ''

/** The session's folder name. A notice goes out without it when the session does not say. */
const projectOf = (cwd: () => Promise<string>) => cwd().then(folder, () => undefined)

export const register: Register = (on, options) => {
  // The TV answers on cable or, when it switches to Wi-Fi, on another address: try each in order.
  const devices = String(options.device ?? '')
    .split(',')
    .map(d => d.trim())
    .filter(d => d !== '')
  const hosts = [...new Set(devices.map(d => d.replace(/:\d+$/, '')))]
  const adb = String(options.adb ?? 'adb')
  // Once a device is paired, notices go encrypted through this command. Empty turns it off.
  const sender = String(options.sender ?? 'notify')
  const lanPort = Number(options.lanPort ?? 8765)

  type Run = (argv: readonly string[], init?: { timeoutMs?: number }) => Promise<{ exitCode: number; stdout: string; stderr: string }>
  type Fetch = (url: string, init: { method: string; headers: Record<string, string>; body: string }) => Promise<{ ok: boolean; status: number; text: string }>
  type Sleep = (ms: number) => Promise<void>

  /** The host that last took a banner, tried first. It outlives a DHCP change only until the next session. */
  let lastHost: string | undefined

  /** Posts [banner] to [host]'s LAN receiver. A silent host gives up after 4 s. */
  async function post(fetch: Fetch, sleep: Sleep, host: string, banner: Banner, errors: string[]): Promise<boolean> {
    try {
      const res = await Promise.race([
        fetch(`http://${host}:${lanPort}/notify`, { method: 'POST', headers: { 'content-type': 'application/json' }, body: lanBody(banner) }),
        sleep(4_000).then(() => undefined),
      ])
      if (res?.ok) return true
      errors.push(`${host}:${lanPort} ${res ? `HTTP ${res.status}` : 'timed out'}`)
    } catch (err) {
      errors.push(`${host}:${lanPort} ${err instanceof Error ? err.message : String(err)}`)
    }
    return false
  }

  /** Asks every address of the /24 around [hosts] who answers /health as TV Notify; the first match, or undefined. */
  async function discover(fetch: Fetch, sleep: Sleep): Promise<string | undefined> {
    const prefixes = [...new Set(hosts.map(h => h.replace(/\.\d+$/, '')))].filter(p => /^\d+\.\d+\.\d+$/.test(p))
    const candidates = prefixes.flatMap(p => Array.from({ length: 254 }, (_, i) => `${p}.${i + 1}`)).filter(h => !hosts.includes(h))
    const probe = async (host: string): Promise<string | undefined> => {
      try {
        const res = await Promise.race([fetch(`http://${host}:${lanPort}/health`, { method: 'GET', headers: {}, body: '' }), sleep(1_500).then(() => undefined)])
        return res?.ok && res.text.includes('"app":"tvnotify"') ? host : undefined
      } catch {
        return undefined
      }
    }
    for (let i = 0; i < candidates.length; i += 64) {
      const found = (await Promise.all(candidates.slice(i, i + 64).map(probe))).find(h => h !== undefined)
      if (found !== undefined) return found
    }
    return undefined
  }

  /** The LAN receiver: the last good host, the configured ones, then whatever answers on the subnet. Resolves the host used. */
  async function sendLan(fetch: Fetch, sleep: Sleep, banner: Banner, errors: string[]): Promise<string | undefined> {
    for (const host of [...new Set([...(lastHost ? [lastHost] : []), ...hosts])]) {
      if (await post(fetch, sleep, host, banner, errors)) return (lastHost = host)
    }
    const found = await discover(fetch, sleep)
    if (found !== undefined && (await post(fetch, sleep, found, banner, errors))) return (lastHost = found)
    return undefined
  }

  /** Sends [banner] to the first adb address that takes it, reconnecting once per address. */
  async function sendAdb(run: Run, banner: Banner, errors: string[]): Promise<string | undefined> {
    for (const device of devices) {
      const shell = () => run([adb, '-s', device, 'shell', broadcastCommand(banner)], { timeoutMs: 15_000 })
      let ran = await shell()
      if (!ran.stdout.includes('Broadcast completed')) {
        await run([adb, 'connect', device], { timeoutMs: 15_000 })
        ran = await shell()
      }
      if (ran.stdout.includes('Broadcast completed')) return device
      errors.push(`${device}: ${(ran.stderr || ran.stdout).trim() || `adb exited ${ran.exitCode}`}`)
    }
    return undefined
  }

  /** Through the notify command: 'sent', 'unpaired' when it has no devices or is missing, or 'failed'. */
  async function sendPaired(run: Run, banner: Banner, errors: string[]): Promise<{ state: 'sent' | 'unpaired' | 'failed'; via: string }> {
    if (sender === '') return { state: 'unpaired', via: '' }
    const argv = [sender, 'send', '--title', banner.title?.trim() || 'Claude Code', '--level', banner.level ?? 'info', '--app', 'Claude Code']
    if (banner.seconds !== undefined) argv.push('--seconds', String(Math.round(banner.seconds)))
    if (banner.project) argv.push('--project', banner.project)
    for (const option of banner.options ?? []) argv.push('--option', option)
    try {
      const ran = await run([...argv, '--', banner.text], { timeoutMs: 30_000 })
      if (ran.exitCode === 0) return { state: 'sent', via: ran.stdout.trim().replace(/\n/g, '; ') }
      if (ran.exitCode === 3 || ran.exitCode === 127) return { state: 'unpaired', via: '' }
      errors.push((ran.stdout.trim() || ran.stderr.trim() || `notify exited ${ran.exitCode}`).replace(/\n/g, '; '))
      return { state: 'failed', via: '' }
    } catch (err) {
      const problem = err instanceof Error ? err.message : String(err)
      if (/ENOENT|not found|no such file/i.test(problem)) return { state: 'unpaired', via: '' } // the command is not installed
      errors.push(`notify: ${problem}`) // it may have hung with devices paired: never repeat the notice in the clear
      return { state: 'failed', via: '' }
    }
  }

  /** The paired route; without one, the LAN (no adb session needed); then adb. Resolves where it was shown, or the error text. */
  async function send(fetch: Fetch, sleep: Sleep, run: Run, banner: Banner): Promise<{ via: string } | { error: string }> {
    const errors: string[] = []
    const paired = await sendPaired(run, banner, errors)
    if (paired.state === 'sent') return { via: paired.via }
    if (paired.state === 'unpaired' && hosts.length === 0) return { error: 'No TV yet: pair one with `notify pair`, or set the plugin\'s TV address.' }
    const host = paired.state === 'unpaired' ? await sendLan(fetch, sleep, banner, errors) : undefined
    if (host !== undefined) return { via: `${host}, LAN` }
    const device = await sendAdb(run, banner, errors)
    if (device !== undefined) return { via: `${device}, adb` }
    return { error: `The TV did not take the notification at any address (${errors.join('; ')})` }
  }

  on('session.start', async ($, e, next) => {
    await $.tool.register({
      name: 'notify',
      description:
        "Shows a banner notification on the user's Android TV (the TV Notify app, over the LAN or adb). " +
        'Use it when the user asks to be notified on the TV, for example when a long task finishes or needs their input. ' +
        'Keep the title short and the text to one or two lines.',
      inputSchema: {
        type: 'object',
        properties: {
          title: { type: 'string', description: 'Short heading; defaults to "Claude Code".' },
          text: { type: 'string', description: 'The message.' },
          level: { type: 'string', enum: [...LEVELS], description: 'Colour of the status dot; default info.' },
          seconds: { type: 'integer', minimum: 2, maximum: 60, description: 'How long it stays on screen.' },
        },
        required: ['text'],
      },
    })
    await $.command.register({ name: 'tv', description: 'Send a notification to the TV: /tv text, or /tv title | text' })
    return next(e)
  })

  on('tool.call', { tool: 'mcp__tv-notify__notify' }, async ($, e) => {
    const input = e as unknown as Banner
    if (typeof input.text !== 'string' || input.text.trim() === '') return { deny: 'notify needs a non-empty text.' }
    const banner = { ...input, project: await projectOf(() => $.session.cwd()), options: undefined }
    const sent = await send((url, init) => $.http.fetch(url, init), ms => $.clock.sleep(ms), (argv, init) => $.process.run(argv, init), banner)
    return 'via' in sent ? { result: `Notice sent (${sent.via}).` } : { result: sent.error, isError: true }
  })

  on('command.run', { command: 'tv' }, async ($, e) => {
    const parsed = parseTvArgs(e.args)
    if (parsed === undefined) return { text: 'Usage: /tv text, or /tv title | text' }
    const banner = { ...parsed, project: await projectOf(() => $.session.cwd()) }
    const sent = await send((url, init) => $.http.fetch(url, init), ms => $.clock.sleep(ms), (argv, init) => $.process.run(argv, init), banner)
    return { text: 'error' in sent ? sent.error : `Notice sent (${sent.via}): ${banner.title ? `${banner.title} — ` : ''}${banner.text}` }
  })

  // What Claude Code waits for goes out by itself, and only encrypted: never over the open receiver or adb.
  let openQuestions = 0

  on('tool.call', { tool: 'AskUserQuestion' }, async ($, e, next) => {
    const banner = questionBanner((e as unknown as { questions?: Question[] }).questions ?? [])
    if (banner === undefined) return next(e)
    const project = await projectOf(() => $.session.cwd())
    const timer = $.clock.after(QUESTION_WAIT_MS, () => void sendPaired((argv, init) => $.process.run(argv, init), { ...banner, project }, []))
    openQuestions++
    try {
      return await next(e)
    } finally {
      openQuestions--
      timer.cancel()
    }
  })

  on('classic.Notification', async ($, e, next) => {
    if (e.notification_type === 'permission_prompt' && openQuestions === 0) {
      const banner: Banner = { title: 'Claude necesita un permiso', text: e.message, level: 'warn', project: folder(e.cwd) }
      $.clock.after(1, () => void sendPaired((argv, init) => $.process.run(argv, init), banner, []))
    }
    return next(e)
  })
}
