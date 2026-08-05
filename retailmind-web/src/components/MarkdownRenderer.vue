<template>
  <div class="markdown-body" v-html="html" />
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({ content: { type: String, default: '' } })

function escapeHtml(value) {
  return String(value || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#039;')
}

function inline(text) {
  let value = escapeHtml(text)
  value = value.replace(/`([^`]+)`/g, '<code>$1</code>')
  value = value.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
  value = value.replace(/__([^_]+)__/g, '<strong>$1</strong>')
  value = value.replace(/\*([^*\n]+)\*/g, '<em>$1</em>')
  value = value.replace(/\[([^\]]+)\]\((https?:\/\/[^\s)]+)\)/g, '<a href="$2" target="_blank" rel="noopener noreferrer">$1</a>')
  return value
}

function isTableDivider(line) {
  return /^\s*\|?\s*:?-{3,}:?\s*(\|\s*:?-{3,}:?\s*)+\|?\s*$/.test(line)
}

function cells(line) {
  return line.trim().replace(/^\|/, '').replace(/\|$/, '').split('|').map(item => item.trim())
}

function renderMarkdown(source) {
  const lines = String(source || '').replace(/\r\n/g, '\n').split('\n')
  const output = []
  let i = 0
  let paragraph = []

  const flushParagraph = () => {
    if (!paragraph.length) return
    output.push(`<p>${paragraph.map(inline).join('<br>')}</p>`)
    paragraph = []
  }

  while (i < lines.length) {
    const line = lines[i]

    if (line.trim().startsWith('```')) {
      flushParagraph()
      const language = line.trim().slice(3).trim()
      const code = []
      i += 1
      while (i < lines.length && !lines[i].trim().startsWith('```')) {
        code.push(lines[i])
        i += 1
      }
      output.push(`<pre><code class="language-${escapeHtml(language)}">${escapeHtml(code.join('\n'))}</code></pre>`)
      i += 1
      continue
    }

    if (i + 1 < lines.length && line.includes('|') && isTableDivider(lines[i + 1])) {
      flushParagraph()
      const headers = cells(line)
      i += 2
      const rows = []
      while (i < lines.length && lines[i].includes('|') && lines[i].trim()) {
        rows.push(cells(lines[i]))
        i += 1
      }
      output.push('<div class="table-wrap"><table><thead><tr>' + headers.map(item => `<th>${inline(item)}</th>`).join('') + '</tr></thead><tbody>' + rows.map(row => '<tr>' + headers.map((_, index) => `<td>${inline(row[index] || '')}</td>`).join('') + '</tr>').join('') + '</tbody></table></div>')
      continue
    }

    const heading = line.match(/^(#{1,4})\s+(.+)$/)
    if (heading) {
      flushParagraph()
      const level = heading[1].length
      output.push(`<h${level}>${inline(heading[2])}</h${level}>`)
      i += 1
      continue
    }

    if (/^\s*---+\s*$/.test(line)) {
      flushParagraph()
      output.push('<hr>')
      i += 1
      continue
    }

    if (/^\s*>\s?/.test(line)) {
      flushParagraph()
      const quote = []
      while (i < lines.length && /^\s*>\s?/.test(lines[i])) {
        quote.push(lines[i].replace(/^\s*>\s?/, ''))
        i += 1
      }
      output.push(`<blockquote>${quote.map(inline).join('<br>')}</blockquote>`)
      continue
    }

    if (/^\s*[-*+]\s+/.test(line)) {
      flushParagraph()
      const items = []
      while (i < lines.length && /^\s*[-*+]\s+/.test(lines[i])) {
        items.push(lines[i].replace(/^\s*[-*+]\s+/, ''))
        i += 1
      }
      output.push(`<ul>${items.map(item => `<li>${inline(item)}</li>`).join('')}</ul>`)
      continue
    }

    if (/^\s*\d+\.\s+/.test(line)) {
      flushParagraph()
      const items = []
      while (i < lines.length && /^\s*\d+\.\s+/.test(lines[i])) {
        items.push(lines[i].replace(/^\s*\d+\.\s+/, ''))
        i += 1
      }
      output.push(`<ol>${items.map(item => `<li>${inline(item)}</li>`).join('')}</ol>`)
      continue
    }

    if (!line.trim()) {
      flushParagraph()
      i += 1
      continue
    }

    paragraph.push(line)
    i += 1
  }
  flushParagraph()
  return output.join('')
}

const html = computed(() => renderMarkdown(props.content))
</script>

<style scoped>
.markdown-body{font-size:14px;line-height:1.75;color:#344054;word-break:break-word}
.markdown-body :deep(h1),.markdown-body :deep(h2),.markdown-body :deep(h3),.markdown-body :deep(h4){color:#172b34;margin:20px 0 10px;line-height:1.35}
.markdown-body :deep(h1){font-size:22px}.markdown-body :deep(h2){font-size:18px}.markdown-body :deep(h3){font-size:16px}.markdown-body :deep(h4){font-size:14px}
.markdown-body :deep(p){margin:9px 0}.markdown-body :deep(strong){color:#172b34}.markdown-body :deep(em){color:#667085}
.markdown-body :deep(ul),.markdown-body :deep(ol){padding-left:22px;margin:9px 0}.markdown-body :deep(li){margin:4px 0}
.markdown-body :deep(blockquote){margin:12px 0;padding:10px 14px;border-left:4px solid #14b8a6;background:#f0fdfa;color:#475467;border-radius:0 8px 8px 0}
.markdown-body :deep(code){font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;background:#f2f4f7;padding:2px 5px;border-radius:4px;font-size:12px}
.markdown-body :deep(pre){background:#101828;color:#d1fae5;padding:14px;border-radius:10px;overflow:auto}.markdown-body :deep(pre code){background:transparent;padding:0;color:inherit}
.markdown-body :deep(hr){border:0;border-top:1px solid #eaecf0;margin:18px 0}.markdown-body :deep(a){color:#0f766e;text-decoration:underline}
.markdown-body :deep(.table-wrap){overflow:auto;margin:12px 0;border:1px solid #eaecf0;border-radius:10px}.markdown-body :deep(table){width:100%;border-collapse:collapse;min-width:520px}.markdown-body :deep(th),.markdown-body :deep(td){padding:9px 12px;border-bottom:1px solid #eaecf0;text-align:left;vertical-align:top}.markdown-body :deep(th){background:#f8fafb;color:#344054;font-weight:700}.markdown-body :deep(tr:last-child td){border-bottom:0}
</style>
