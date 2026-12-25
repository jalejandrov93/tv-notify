import { expect, mock, test } from 'claude-code/testing'
import { broadcastCommand, lanBody, parseTvArgs, questionBanner } from './register'

const RAN = { isStdoutTruncated: false, isStderrTruncated: false }
const DONE = { ...RAN, exitCode: 0, stdout: 'Broadcasting: Intent { ... }\nBroadcast completed: result=0\n', stderr: '' }
/** What an app without the LAN receiver (or a TV that is off) gives back. */
const LAN_DOWN = { value: { status: 503, ok: false, headers: {}, text: '' } }

test('quotes the banner for the TV shell', () => {
  expect(broadcastCommand({ title: "It's done", text: 'Build ok', level: 'ok', seconds: 8 })).toBe(
    "am broadcast -n dev.alejandro.tvnotify/.NotifyReceiver -a dev.alejandro.tvnotify.NOTIFY " +
      "--es title 'It'\\''s done' --es text 'Build ok' --es level ok --ei seconds 8",
  )
  expect(broadcastCommand({ text: 'hi' })).toContain("--es title 'Claude Code'")
})

test('/tv takes text, or title | text', () => {
  expect(parseTvArgs('  hola  ')).toEqual({ text: 'hola', level: 'info' })
  expect(parseTvArgs('Cena | ya está lista')).toEqual({ title: 'Cena', text: 'ya está lista', level: 'info' })
  expect(parseTvArgs('')).toBe(undefined)
})

test('the tool sends one broadcast to the configured TV', { options: { sender: '', device: '10.0.0.9:5555', adb: '/bin/adb' } }, async ($, on) => {
  const calls: string[][] = []
  on('http.fetch', () => LAN_DOWN)
  on('process.run', (_$, e) => {
    calls.push([...e.argv])
    return { value: DONE }
  })
  const ran = await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'Tests passed', level: 'ok' })
  expect(ran.isError).toBe(undefined)
  expect(calls.length).toBe(1)
  expect(calls[0]?.slice(0, 4)).toEqual(['/bin/adb', '-s', '10.0.0.9:5555', 'shell'])
  expect(calls[0]?.[4]).toContain("--es text 'Tests passed' --es level ok")
})

test('reconnects once per address, tries the next, and says so when all fail', { options: { sender: '', device: '192.0.2.10:5555,192.0.2.20:5555', adb: '/bin/adb' } }, async ($, on) => {
  const calls: string[][] = []
  on('http.fetch', () => LAN_DOWN)
  on('process.run', (_$, e) => {
    calls.push([...e.argv])
    return { value: { ...RAN, exitCode: 1, stdout: '', stderr: 'adb: device not found' } }
  })
  const ran = await $.command.run({ command: 'tv', args: 'hola' } as Parameters<typeof $.command.run>[0])
  expect(calls.map(c => `${c[1]} ${c[2]}`)).toEqual([
    '-s 192.0.2.10:5555', 'connect 192.0.2.10:5555', '-s 192.0.2.10:5555',
    '-s 192.0.2.20:5555', 'connect 192.0.2.20:5555', '-s 192.0.2.20:5555',
  ])
  expect(ran.text).toContain('did not take the notification at any address')
})

test('falls back to the Wi-Fi address when the cable does not answer', { options: { sender: '', device: '192.0.2.10:5555,192.0.2.20:5555', adb: '/bin/adb' } }, async ($, on) => {
  const calls: string[][] = []
  on('http.fetch', () => LAN_DOWN)
  on('process.run', (_$, e) => {
    calls.push([...e.argv])
    const onCable = e.argv[2] === '192.0.2.20:5555' && e.argv[3] === 'shell'
    return { value: onCable ? DONE : { ...RAN, exitCode: 1, stdout: '', stderr: 'adb: device not found' } }
  })
  const ran = await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'Listo' })
  expect(ran.isError).toBe(undefined)
  expect(calls.at(-1)?.slice(0, 4)).toEqual(['/bin/adb', '-s', '192.0.2.20:5555', 'shell'])
})

test('the LAN body carries the banner as JSON', () => {
  expect(JSON.parse(lanBody({ title: '  ', text: 'Build ok', level: 'ok', seconds: 7.6 }))).toEqual(
    { title: 'Claude Code', text: 'Build ok', level: 'ok', seconds: 8 },
  )
  expect(JSON.parse(lanBody({ text: 'hi' }))).toEqual({ title: 'Claude Code', text: 'hi', level: 'info' })
})

test('sends over the LAN first and does not touch adb when the TV answers', { options: { sender: '', device: '10.0.0.9:5555' } }, async ($, on) => {
  const fetched: { url: string; method?: string; body?: string }[] = []
  const ran: string[][] = []
  // The kit ends sleeps at once; a wait that outlasts the request lets the answer win, as on the TV.
  on('clock.sleep', () => new Promise<never>(() => {}))
  on('http.fetch', (_$, e) => {
    fetched.push({ url: e.url, method: e.init?.method, body: e.init?.body })
    return { value: { status: 200, ok: true, headers: {}, text: '{"ok":true}' } }
  })
  on('process.run', (_$, e) => {
    ran.push([...e.argv])
    return { value: DONE }
  })
  const out = await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'Tests passed', level: 'ok' })
  expect(out.isError).toBe(undefined)
  expect(fetched).toEqual([{ url: 'http://10.0.0.9:8765/notify', method: 'POST', body: lanBody({ text: 'Tests passed', level: 'ok' }) }])
  expect(ran.length).toBe(0)
  expect(JSON.stringify(out)).toContain('10.0.0.9, LAN')
})

test('falls back to adb when the LAN refuses the request', { options: { sender: '', device: '10.0.0.9:5555', adb: '/bin/adb' } }, async ($, on) => {
  const ran: string[][] = []
  on('http.fetch', () => LAN_DOWN)
  on('process.run', (_$, e) => {
    ran.push([...e.argv])
    return { value: DONE }
  })
  const out = await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'Listo' })
  expect(out.isError).toBe(undefined)
  expect(ran.map(c => c.slice(0, 4))).toEqual([['/bin/adb', '-s', '10.0.0.9:5555', 'shell']])
  expect(JSON.stringify(out)).toContain('10.0.0.9:5555, adb')
})

test('gives up on a silent host and falls back to adb', { options: { sender: '', device: '10.0.0.9:5555', adb: '/bin/adb' } }, async ($, on) => {
  const ran: string[][] = []
  on('http.fetch', () => new Promise<never>(() => {}))
  on('process.run', (_$, e) => {
    ran.push([...e.argv])
    return { value: DONE }
  })
  const out = await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'Listo' })
  expect(out.isError).toBe(undefined)
  expect(ran.length).toBe(1)
})

/** A TV that moved to another address: only [at] answers /health as TV Notify and takes the banner. */
function tvAt(at: string, urls: string[], health = '{"ok":true,"app":"tvnotify"}') {
  return (_$: unknown, e: { url: string; init?: { method?: string } }) => {
    urls.push(`${e.init?.method ?? 'GET'} ${e.url}`)
    if (!e.url.startsWith(`http://${at}:8765/`)) throw new Error('connection refused')
    return { value: { status: 200, ok: true, headers: {}, text: e.url.endsWith('/health') ? health : '{"ok":true}' } }
  }
}

test('finds the TV on the subnet when its address changed, then tries that address first', { options: { sender: '', device: '192.0.2.10:5555', adb: '/bin/adb' } }, async ($, on) => {
  const urls: string[] = []
  const ran: string[][] = []
  on('clock.sleep', () => new Promise<never>(() => {}))
  on('http.fetch', tvAt('192.0.2.77', urls))
  on('process.run', (_$, e) => {
    ran.push([...e.argv])
    return { value: DONE }
  })
  const first = await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'Uno' })
  expect(first.isError).toBe(undefined)
  expect(JSON.stringify(first)).toContain('192.0.2.77, LAN')
  expect(urls).toContain('GET http://192.0.2.77:8765/health')
  expect(urls.at(-1)).toBe('POST http://192.0.2.77:8765/notify')

  urls.length = 0
  await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'Dos' })
  expect(urls).toEqual(['POST http://192.0.2.77:8765/notify'])
  expect(ran.length).toBe(0)
})

test('does not take another web server on the same port for the TV', { options: { sender: '', device: '192.0.2.10:5555', adb: '/bin/adb' } }, async ($, on) => {
  const urls: string[] = []
  on('clock.sleep', () => new Promise<never>(() => {}))
  on('http.fetch', tvAt('192.0.2.99', urls, '{"ok":true}'))
  on('process.run', () => ({ value: DONE }))
  const out = await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'Listo' })
  expect(JSON.stringify(out)).toContain('adb')
  expect(urls.some(u => u.startsWith('POST http://192.0.2.99'))).toBe(false)
})

/** What the notify command gives back, by exit code; adb always works. */
function withSender(exitCode: number, stdout: string, ran: string[][], urls: string[], on: any) {
  on('clock.sleep', () => new Promise<never>(() => {}))
  on('http.fetch', (_$: unknown, e: { url: string }) => {
    urls.push(e.url)
    return { value: { status: 200, ok: true, headers: {}, text: '{"ok":true}' } }
  })
  on('process.run', (_$: unknown, e: { argv: readonly string[] }) => {
    ran.push([...e.argv])
    return { value: e.argv[0] === '/bin/notify' ? { ...RAN, exitCode, stdout, stderr: '' } : DONE }
  })
}

test('sends through the paired notify command, without a clear copy on the network', { options: { sender: '/bin/notify', adb: '/bin/adb' } }, async ($, on) => {
  const ran: string[][] = [], urls: string[] = []
  withSender(0, 'Tele: enviado\n', ran, urls, on)
  const out = await $.tool.call({ tool: 'mcp__tv-notify__notify', text: '--raro', title: 'T', level: 'ok', seconds: 8 })
  expect(out.isError).toBe(undefined)
  expect(ran).toEqual([['/bin/notify', 'send', '--title', 'T', '--level', 'ok', '--app', 'Claude Code', '--seconds', '8', '--', '--raro']])
  expect(urls.length).toBe(0)
})

test('with nothing paired yet it uses the open LAN receiver', { options: { sender: '/bin/notify', device: '10.0.0.9:5555', adb: '/bin/adb' } }, async ($, on) => {
  const ran: string[][] = [], urls: string[] = []
  withSender(3, '', ran, urls, on)
  await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'x' })
  expect(urls).toEqual(['http://10.0.0.9:8765/notify'])
})

test('when a paired device fails it goes to adb, never to the open receiver', { options: { sender: '/bin/notify', device: '10.0.0.9:5555', adb: '/bin/adb' } }, async ($, on) => {
  const ran: string[][] = [], urls: string[] = []
  withSender(1, 'Tele: no responde', ran, urls, on)
  await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'x' })
  expect(urls.length).toBe(0)
  expect(ran.at(-1)?.[0]).toBe('/bin/adb')
})

test('says how to start when there is no TV', { options: { sender: '', device: '' } }, async $ => {
  const out = await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'x' })
  expect(out.isError).toBe(true)
  expect(JSON.stringify(out)).toContain('notify pair')
})

const QUESTION = { question: '¿Qué base uso?', header: 'Base', multiSelect: false, options: [{ label: 'Postgres', description: 'Ya se usa' }, { label: 'SQLite', description: '' }] }
type Body = Extract<Parameters<typeof test>[1], (...args: never[]) => unknown>
/** Starts a question that stays open until [answer] is called. */
const openQuestion = ($: Parameters<Body>[0], on: Parameters<Body>[1]) => {
  const calls: string[][] = []
  let answer = () => {}
  on('process.run', (_$, e) => {
    calls.push([...e.argv])
    return { value: { ...RAN, exitCode: 0, stdout: 'Celular: enviado\n', stderr: '' } }
  })
  on('session.cwd', () => ({ value: '/home/me/code/demo' }))
  on('classic.Notification', () => ({}))
  on('tool.call', { tool: 'AskUserQuestion' }, () => new Promise(resolve => { answer = () => resolve({ result: 'Postgres' }) }))
  const done = $.tool.call({ tool: 'AskUserQuestion', questions: [QUESTION] } as Parameters<typeof $.tool.call>[0])
  return { calls, done, answer: () => answer() }
}

test('a question left open for ten seconds goes out with its options', { options: { sender: 'notify' } }, async ($, on) => {
  const clock = mock.clock(on)
  const { calls, done, answer } = openQuestion($, on)
  await clock.advance(9_000)
  expect(calls.length).toBe(0)
  await clock.advance(1_500)
  await clock.settle()
  expect(calls.length).toBe(1)
  const argv = calls[0] ?? []
  expect(argv.slice(0, 6)).toEqual(['notify', 'send', '--title', '¿Qué base uso?', '--level', 'warn'])
  expect(argv.filter((_, i) => argv[i - 1] === '--option')).toEqual(['Postgres\tYa se usa', 'SQLite'])
  expect(argv.filter((_, i) => argv[i - 1] === '--project')).toEqual(['demo'])
  expect(argv.slice(-2)).toEqual(['--', 'Base'])
  await $.classic.Notification({ message: 'Claude needs your attention', notification_type: 'permission_prompt' })
  await clock.advance(10)
  await clock.settle()
  expect(calls.length).toBe(1)
  answer()
  await done
})

test('a question answered at once sends nothing', { options: { sender: 'notify' } }, async ($, on) => {
  const clock = mock.clock(on)
  const { calls, done, answer } = openQuestion($, on)
  await clock.advance(3_000)
  answer()
  await done
  await clock.advance(20_000)
  expect(calls.length).toBe(0)
})

test('a permission that waits is sent; other notifications are not', { options: { sender: 'notify' } }, async ($, on) => {
  const clock = mock.clock(on)
  on('classic.Notification', () => ({}))
  const calls: string[][] = []
  on('process.run', (_$, e) => {
    calls.push([...e.argv])
    return { value: { ...RAN, exitCode: 0, stdout: '', stderr: '' } }
  })
  await $.classic.Notification({ message: 'Claude is waiting for your input', notification_type: 'idle_prompt' })
  expect(calls.length).toBe(0)
  await $.classic.Notification({ message: 'Claude needs your permission to use Bash', notification_type: 'permission_prompt' })
  await clock.advance(10)
  await clock.settle()
  expect(calls.length).toBe(1)
  expect(calls[0]).toContain('Claude necesita un permiso')
  expect(calls[0]?.at(-1)).toBe('Claude needs your permission to use Bash')
})

test('several questions: the first one, and how many more', () => {
  expect(questionBanner([QUESTION, QUESTION, QUESTION])?.text).toBe('Base. Hay 2 preguntas más.')
  expect(questionBanner([])).toBe(undefined)
})

test('says what each device answered, never that the TV showed it when it did not', { options: { sender: 'notify' } }, async ($, on) => {
  on('process.run', () => ({ value: { ...RAN, exitCode: 0, stdout: 'Tele: no responde\nCelular: enviado\n', stderr: '' } }))
  const tool = await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'hola' })
  expect(String(tool.result)).toBe('Notice sent (Tele: no responde; Celular: enviado).')
  const command = await $.command.run({ command: 'tv', args: 'hola' } as Parameters<typeof $.command.run>[0])
  expect(command.text).toBe('Notice sent (Tele: no responde; Celular: enviado): hola')
})

test('a command that hangs never sends a clear copy; a missing one falls back to the open receiver', { options: { sender: 'notify', device: '10.0.0.9:5555' } }, async ($, on) => {
  mock.clock(on)
  let problem = 'the command was still running after 30000 ms'
  let posts = 0
  on('http.fetch', () => {
    posts++
    return { value: { status: 200, ok: true, headers: {}, text: '{"ok":true}' } }
  })
  on('process.run', (_$, e) => {
    if (e.argv[0] === 'notify') return { deny: problem }
    return { value: DONE }
  })
  await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'secreto' })
  expect(posts).toBe(0)
  problem = 'Executable not found in $PATH: "notify"'
  await $.tool.call({ tool: 'mcp__tv-notify__notify', text: 'hola' })
  expect(posts).toBe(1)
})
