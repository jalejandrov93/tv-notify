// Sends sealed notices to phones through Firebase Cloud Messaging. Never prints the account or an access token.
import { sign } from 'node:crypto'
import { setTimeout as sleep } from 'node:timers/promises'

const SCOPE = 'https://www.googleapis.com/auth/firebase.messaging'
const LOGIN = 'https://oauth2.googleapis.com/token'
const b64 = value => Buffer.from(JSON.stringify(value)).toString('base64url')

export function buildJwt(account, nowSeconds) {
  const claims = { iss: account.client_email, scope: SCOPE, aud: LOGIN, iat: nowSeconds, exp: nowSeconds + 3600 }
  const head = `${b64({ alg: 'RS256', typ: 'JWT' })}.${b64(claims)}`
  return `${head}.${sign('RSA-SHA256', Buffer.from(head), account.private_key).toString('base64url')}`
}

/** Urgent wakes a sleeping phone. Progress is silent on the phone, so it goes unhurried and expires in an hour. */
export function message(token, envelope, level) {
  const quiet = level === 'info'
  return { token, data: { e: JSON.stringify(envelope) }, android: { priority: quiet ? 'NORMAL' : 'HIGH', ttl: quiet ? '3600s' : '604800s' } }
}

export const errorCode = (status, body) => body?.error?.details?.find(d => d.errorCode)?.errorCode ?? body?.error?.status ?? `HTTP ${status}`

const REASONS = { UNREGISTERED: 'Google ya no lo reconoce: hay que vincularlo de nuevo', SENDER_ID_MISMATCH: 'es de otro proyecto de Firebase: hay que vincularlo de nuevo' }

/** A function that sends one envelope and resolves with nothing, or with why it failed. One login serves them all. */
export function pusher(readAccount, { fetch = globalThis.fetch, waitMs = 1_000 } = {}) {
  let session
  const login = async () => {
    const account = readAccount()
    const assertion = buildJwt(account, Math.floor(Date.now() / 1000))
    const body = new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion })
    const res = await fetch(LOGIN, { method: 'POST', body, signal: AbortSignal.timeout(8_000) })
    const answer = await res.json().catch(() => ({}))
    if (!res.ok) throw Object.assign(new Error(`Google rechazó la cuenta de servicio (${answer.error ?? res.status})`), { refused: true })
    return { bearer: answer.access_token, url: `https://fcm.googleapis.com/v1/projects/${account.project_id}/messages:send` }
  }
  return async (token, envelope, level) => {
    const body = JSON.stringify({ message: message(token, envelope, level) })
    let failure
    for (let attempt = 0; attempt < 2; attempt++) { // asking twice is safe: the phone drops repeated notices
      if (attempt > 0) await sleep(waitMs)
      try {
        const { bearer, url } = await (session ??= login())
        const res = await fetch(url, { method: 'POST', body, headers: { authorization: `Bearer ${bearer}`, 'content-type': 'application/json' }, signal: AbortSignal.timeout(8_000) })
        if (res.ok) return undefined
        const code = errorCode(res.status, await res.json().catch(() => undefined))
        failure = REASONS[code] ?? `Google respondió ${code}`
        if (res.status < 500 && res.status !== 429) return failure
      } catch (error) {
        session = undefined
        if (error.code === 'ENOENT') return 'envío por internet sin configurar: falta service-account.json'
        if (error.refused) return error.message
        if (!(error instanceof TypeError) && error.name !== 'TimeoutError') return `no se pudo usar service-account.json (${error.code ?? error.name})`
        failure = 'sin conexión con Google'
      }
    }
    return failure
  }
}
