// 토벌 시간 서버. 설치마다 만든 고유 ID별로 토벌 출발 시각을 서버 시계로 기록하고, 보상을 받을 때 시간이 다 됐는지 확인합니다.
//   POST /expedition/start    {id}         -> {now, startedAt}
//   POST /expedition/collect  {id, hours}  -> {ok, now, startedAt}   (기록이 없으면 startedAt 은 null)
// 실행: PORT=<포트> DATA_FILE=<기록 파일> node server.js
const http = require('node:http')
const fs = require('node:fs')

const PORT = Number(process.env.PORT || 8080)
const DATA_FILE = process.env.DATA_FILE || './expeditions.json'
const MAX_BODY = 1024
const MAX_RECORDS = 100000
const KEEP_MS = 60 * 24 * 3600 * 1000
const ID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/

/** 설치 ID -> 출발 시각(ms) */
let started = new Map()
try {
  started = new Map(Object.entries(JSON.parse(fs.readFileSync(DATA_FILE, 'utf8'))))
} catch (error) {
  if (error.code !== 'ENOENT') throw error
}

function save() {
  fs.writeFileSync(DATA_FILE + '.tmp', JSON.stringify(Object.fromEntries(started)))
  fs.renameSync(DATA_FILE + '.tmp', DATA_FILE)
}

/** 오래 찾아가지 않은 기록을 지웁니다. */
function prune(now) {
  for (const [id, at] of started) if (now - at > KEEP_MS) started.delete(id)
}

function start(id, now) {
  if (!started.has(id) && started.size >= MAX_RECORDS) prune(now)
  if (!started.has(id) && started.size >= MAX_RECORDS) return null
  started.set(id, now)
  save()
  return { now, startedAt: now }
}

function collect(id, hours, now) {
  const startedAt = started.get(id)
  if (startedAt === undefined) return { ok: false, now, startedAt: null }
  const ok = now >= startedAt + hours * 3600000
  if (ok) {
    started.delete(id)
    save()
  }
  return { ok, now, startedAt }
}

function reply(response, status, body) {
  response.writeHead(status, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' })
  response.end(JSON.stringify(body))
}

http.createServer((request, response) => {
  if (request.method !== 'POST') return reply(response, 404, { error: 'not found' })
  let text = ''
  request.on('data', (chunk) => {
    text += chunk
    if (text.length > MAX_BODY) request.destroy()
  })
  request.on('end', () => {
    let body
    try {
      body = JSON.parse(text)
    } catch {
      return reply(response, 400, { error: 'bad json' })
    }
    if (typeof body?.id !== 'string' || !ID_PATTERN.test(body.id)) return reply(response, 400, { error: 'bad id' })
    const now = Date.now()
    if (request.url === '/expedition/start') {
      const result = start(body.id, now)
      return result ? reply(response, 200, result) : reply(response, 503, { error: 'full' })
    }
    if (request.url === '/expedition/collect') {
      if (typeof body.hours !== 'number' || !(body.hours > 0) || body.hours > 24 * 30) return reply(response, 400, { error: 'bad hours' })
      return reply(response, 200, collect(body.id, body.hours, now))
    }
    reply(response, 404, { error: 'not found' })
  })
}).listen(PORT, '127.0.0.1')
