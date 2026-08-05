import fs from 'node:fs'
import path from 'node:path'
import os from 'node:os'
import { spawnSync } from 'node:child_process'

const root = path.resolve('src')
const files = []
const walk = (dir) => {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const file = path.join(dir, entry.name)
    if (entry.isDirectory()) walk(file)
    else if (entry.name.endsWith('.js') || entry.name.endsWith('.vue')) files.push(file)
  }
}
walk(root)

let checked = 0
for (const file of files) {
  let source = fs.readFileSync(file, 'utf8')
  if (file.endsWith('.vue')) {
    const match = source.match(/<script(?: setup)?>([\s\S]*?)<\/script>/)
    if (!match) continue
    source = match[1]
  }
  const temp = path.join(os.tmpdir(), `retailmind-${checked}.mjs`)
  fs.writeFileSync(temp, source)
  const result = spawnSync(process.execPath, ['--check', temp], { encoding: 'utf8' })
  fs.rmSync(temp, { force: true })
  if (result.status !== 0) {
    console.error(`语法检查失败：${file}`)
    console.error(result.stderr)
    process.exit(result.status || 1)
  }
  checked += 1
}
console.log(`JavaScript 语法检查通过，共 ${checked} 个文件。`)
