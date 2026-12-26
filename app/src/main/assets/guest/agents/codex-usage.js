#!/usr/local/bin/node
// Codex writes its plan limits into its own session files. Reads the newest ones, never the login.
const fs = require('fs'), path = require('path')
const root = path.join(process.env.CODEX_HOME || `${process.env.HOME}/.codex`, 'sessions')
const list = d => { try { return fs.readdirSync(d).sort().reverse() } catch { return [] } }
const files = []
outer: for (const y of list(root)) for (const m of list(path.join(root, y))) for (const day of list(path.join(root, y, m)))
  for (const f of list(path.join(root, y, m, day))) { if (f.endsWith('.jsonl')) files.push(path.join(root, y, m, day, f)); if (files.length >= 20) break outer }
const tail = f => { // the last 256 KB is enough, and session files can be large
  const fd = fs.openSync(f, 'r')
  try { const size = fs.fstatSync(fd).size, n = Math.min(size, 262144), b = Buffer.alloc(n); fs.readSync(fd, b, 0, n, size - n); return b.toString('utf8') } finally { fs.closeSync(fd) }
}
const label = m => m === 300 ? '5 hours' : m === 10080 ? '7 days' : m >= 1440 ? `${Math.round(m / 1440)} days` : `${Math.round(m / 60)} hours`
for (const f of files) {
  let lines; try { lines = tail(f).split('\n').reverse() } catch { continue }
  for (const line of lines) {
    if (!line.includes('"rate_limits"')) continue
    let e; try { e = JSON.parse(line) } catch { continue }
    const r = e.payload?.rate_limits, when = Math.floor(Date.parse(e.timestamp) / 1000) || 0
    const rows = [r?.primary, r?.secondary].filter(w => w && Number.isFinite(w.used_percent) && w.window_minutes)
    if (!rows.length) continue
    for (const w of rows) console.log(['codex', label(w.window_minutes), Math.round(w.used_percent), Number(w.resets_at) || 0, when].join('\t'))
    process.exit(0)
  }
}
