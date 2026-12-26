#!/usr/local/bin/node
// Claude Code sends this its session details after each reply. That is the official way to see plan
// limits, so nothing here reads the user's login. Shows them, and saves them for the Agents screen.
const fs = require('fs')
let d = {}
try { d = JSON.parse(fs.readFileSync(0, 'utf8')) } catch {}
const limits = d.rate_limits || {}
const rows = [['five_hour', '5 hours', '5h'], ['seven_day', '7 days', 'week']]
  .filter(([key]) => Number.isFinite(limits[key]?.used_percentage))
  .map(([key, name, short]) => ({ name, short, used: Math.round(limits[key].used_percentage), resets: Number(limits[key].resets_at) || 0 }))
if (rows.length) {
  const dir = `${process.env.HOME}/.local/state/infina/usage`, now = Math.floor(Date.now() / 1000)
  try {
    fs.mkdirSync(dir, { recursive: true })
    const tmp = `${dir}/.claude.${process.pid}`
    fs.writeFileSync(tmp, rows.map(r => `claude\t${r.name}\t${r.used}\t${r.resets}\t${now}\n`).join(''))
    fs.renameSync(tmp, `${dir}/claude`)
  } catch {}
}
console.log([d.model?.display_name, ...rows.map(r => `${r.short} ${r.used}%`)].filter(Boolean).join('  '))
