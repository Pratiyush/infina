// Earlier conversations of every agent, newest first: project, agent, id, time (Unix seconds), first message.
// Reads only the start of each file, and never a sign-in. Usage: node conversations.js PROJECTS_DIR [PROJECT]
const fs = require('fs'), path = require('path'), os = require('os')
const root = process.argv[2], only = process.argv[3], H = os.homedir(), rows = []
const quiet = (f, or) => { try { return f() } catch { return or } }
const list = d => quiet(() => fs.readdirSync(d), [])
const clean = t => String(t || '').replace(/<[^>]*>/g, ' ').replace(/[\x00-\x1f\x7f\s]+/g, ' ').trim().slice(0, 120)
const names = only ? [only] : list(root).filter(n => quiet(() => fs.statSync(path.join(root, n)).isDirectory(), false))
const projectOf = dir => { const r = path.relative(root, dir || '/'); const n = r.split(path.sep)[0]; return n && n !== '..' && names.includes(n) ? n : null }
const account = (a, own) => { const n = quiet(() => fs.readFileSync(`${H}/.config/infina/accounts/${a}.active`, 'utf8').trim(), ''); const d = `${H}/.config/infina/accounts/${a}/${n}`; return n && fs.existsSync(d) ? d : own }
const add = (project, agent, id, time, title) => { if (project && /^[A-Za-z0-9_-]{6,80}$/.test(id) && title) rows.push([project, agent, id, Math.floor(time), title]) }
const lines = (file, bytes) => quiet(() => {
  const fd = fs.openSync(file, 'r'), b = Buffer.alloc(bytes); const n = fs.readSync(fd, b, 0, bytes, 0); fs.closeSync(fd)
  return b.toString('utf8', 0, n).split('\n').map(l => quiet(() => JSON.parse(l), null)).filter(Boolean)
}, [])
const text = c => typeof c === 'string' ? c : Array.isArray(c) ? c.filter(x => x && typeof x.text === 'string').map(x => x.text).join(' ') : ''
const newest = files => files.map(f => [f, quiet(() => fs.statSync(f).mtimeMs / 1000, 0)]).filter(x => x[1]).sort((a, b) => b[1] - a[1])

for (const n of names) {
  const dir = path.join(account('claude', `${H}/.claude`), 'projects', path.join(root, n).replace(/[^A-Za-z0-9]/g, '-'))
  for (const [f, t] of newest(list(dir).filter(x => x.endsWith('.jsonl')).map(x => path.join(dir, x))).slice(0, 15)) {
    const first = lines(f, 131072).find(l => l.type === 'user' && !l.isMeta && !l.isSidechain && clean(text(l.message && l.message.content)) && !/^\s*<(command-|local-command)/.test(text(l.message.content)))
    if (first) add(n, 'claude', path.basename(f, '.jsonl'), t, clean(text(first.message.content)))
  }
}

const codex = path.join(account('codex', `${H}/.codex`), 'sessions'), found = []
for (const y of list(codex).sort().reverse()) for (const m of list(`${codex}/${y}`).sort().reverse()) for (const d of list(`${codex}/${y}/${m}`).sort().reverse())
  if (found.length < 150) found.push(...list(`${codex}/${y}/${m}/${d}`).filter(x => x.endsWith('.jsonl')).map(x => `${codex}/${y}/${m}/${d}/${x}`))
for (const [f, t] of newest(found).slice(0, 80)) {
  const l = lines(f, 131072), meta = (l.find(x => x.type === 'session_meta') || {}).payload || {}
  // Codex puts its own notes in front as if the user had said them. Those begin with a tag or name a file.
  const said = l.filter(x => x.type === 'response_item' && x.payload && x.payload.type === 'message' && x.payload.role === 'user').map(x => text(x.payload.content)).find(x => x.trim() && !/^\s*(<|# AGENTS\.md)/.test(x))
  if (said) add(projectOf(meta.cwd), 'codex', String(meta.id || ''), t, clean(said))
}

quiet(() => {
  process.removeAllListeners('warning')
  const { DatabaseSync } = require('node:sqlite')
  const file = list(`${H}/.local/share/opencode`).filter(x => /^opencode.*\.db$/.test(x))[0]
  if (!file) return
  const db = new DatabaseSync(`${H}/.local/share/opencode/${file}`, { readOnly: true })
  for (const s of db.prepare('select id, title, directory, time_updated from session where parent_id is null order by time_updated desc limit 60').all()) add(projectOf(s.directory), 'opencode', s.id, s.time_updated / 1000, clean(s.title))
  db.close()
})

// Antigravity keeps its text in a format of its own, so only the latest one per project is known, by name.
quiet(() => {
  const A = `${H}/.gemini/antigravity-cli`, last = JSON.parse(fs.readFileSync(`${A}/cache/last_conversations.json`, 'utf8'))
  for (const [dir, id] of Object.entries(last)) {
    const f = list(`${A}/conversations`).find(x => x.startsWith(String(id)))
    if (f) add(projectOf(dir), 'agy', String(id), fs.statSync(`${A}/conversations/${f}`).mtimeMs / 1000, '-')
  }
})

rows.sort((a, b) => b[3] - a[3])
if (rows.length) console.log(rows.map(r => r.join('\t')).join('\n'))
