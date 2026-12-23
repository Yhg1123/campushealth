// 【前后端测试】【模块索引】按真实菜单名检查 IDEA 搜索标签，只统计源码行注释。
import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync, readdirSync} from 'node:fs'
import {join} from 'node:path'
import {fileURLToPath} from 'node:url'

const root = fileURLToPath(new URL('../../', import.meta.url))
const read = path => readFileSync(join(root, path), 'utf8')

// 只读静态菜单，不执行依赖浏览器和登录会话的 store。
const menu = read('frontend/src/server-store.js').match(/export const menus\s*=\s*\{([\s\S]*?)\n\}/)?.[1]
const names = new Set(Array.from((menu ?? '').matchAll(/\[\s*['"]\w+['"]\s*,\s*['"]([^'"]+)['"]\s*,/g), m => m[1]))
const index = read('docs/模块代码索引.md')

function tagsIn(directories) {
  const tags = new Set()
  for (const dir of directories) {
    for (const path of readdirSync(join(root, dir), {recursive:true})) {
      if (!/\.(?:vue|[cm]?js|java)$/.test(path)) continue
      const code = read(join(dir, path))
      for (const match of code.matchAll(/^[ \t]*\/\/[ \t]*(【[^】\n]+】 ?【[^】\n]+】)/gm)) tags.add(match[1])
    }
  }
  return tags
}

test('三端菜单均可按原名在模块索引中查找', () => {
  assert.ok(names.size > 0, '未读到菜单，请核对 server-store.js 的菜单声明')
  for (const name of names) {
    for (const side of ['前端','后端']) assert.ok(index.includes('【'+side+'】【'+name+'】'), '索引缺少'+side+name)
  }
})

for (const [side, directories] of Object.entries({
  前端:['frontend/src'],
  后端:['backend/src/main/java'],
  前端测试:['frontend/tests'],
  后端测试:['backend/src/test/java','scripts']
})) {
  test(side+'菜单注释可以在实际代码中搜到', () => {
    const tags = tagsIn(directories)
    const missing = []
    const gaps = side.endsWith('测试') ? [''] : ['', ' ']
    for (const name of names) {
      for (const gap of gaps) {
        const tag = '【'+side+'】'+gap+'【'+name+'】'
        if (!tags.has(tag)) missing.push(tag)
      }
    }
    assert.deepEqual(missing, [], '请补充源码注释 '+missing.join('、'))
  })
}
