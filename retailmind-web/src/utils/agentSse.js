import { tokenStorage } from './storage'

function parseErrorBody(text, status) {
  try {
    const body = JSON.parse(text)
    if (typeof body?.detail === 'string') return body.detail
    if (Array.isArray(body?.detail)) return body.detail.map(item => item?.msg || JSON.stringify(item)).join('；')
    if (body?.message) return body.message
  } catch {}
  return text || `Agent 流式请求失败：HTTP ${status}`
}

export async function postAgentSse(path, payload, { onEvent, onError, signal } = {}) {
  const base = import.meta.env.VITE_AGENT_API_BASE_URL || '/agent-api'
  try {
    const response = await fetch(`${base}${path}`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${tokenStorage.get()}`,
      },
      body: JSON.stringify(payload),
      signal,
    })
    if (!response.ok || !response.body) {
      const text = await response.text()
      throw new Error(parseErrorBody(text, response.status))
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''

    const dispatchChunk = (chunk) => {
      let event = 'message'
      const dataLines = []
      for (const line of chunk.split('\n')) {
        if (line.startsWith('event:')) event = line.slice(6).trim()
        if (line.startsWith('data:')) dataLines.push(line.slice(5).trim())
      }
      const raw = dataLines.join('\n')
      if (!raw) return
      let data = raw
      try { data = JSON.parse(raw) } catch {}
      onEvent?.({ event, data })
    }

    try {
      while (true) {
        const { done, value } = await reader.read()
        if (done) {
          buffer += decoder.decode().replace(/\r\n/g, '\n')
          break
        }
        buffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n')
        const chunks = buffer.split('\n\n')
        buffer = chunks.pop() || ''
        for (const chunk of chunks) dispatchChunk(chunk)
      }
      if (buffer.trim()) dispatchChunk(buffer)
    } finally {
      reader.releaseLock()
    }
  } catch (error) {
    if (error.name !== 'AbortError') onError?.(error)
    throw error
  }
}
