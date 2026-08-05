import { tokenStorage } from './storage'

export async function connectSse(path, { onEvent, onError, signal } = {}) {
  const base = import.meta.env.VITE_API_BASE_URL || '/api'
  try {
    const response = await fetch(`${base}${path}`, {
      headers: { Authorization: `Bearer ${tokenStorage.get()}` },
      signal,
    })
    if (!response.ok || !response.body) throw new Error(`SSE连接失败：HTTP ${response.status}`)
    const reader = response.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''
    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      const chunks = buffer.split('\n\n')
      buffer = chunks.pop() || ''
      for (const chunk of chunks) {
        let event = 'message'
        const dataLines = []
        for (const line of chunk.split('\n')) {
          if (line.startsWith('event:')) event = line.slice(6).trim()
          if (line.startsWith('data:')) dataLines.push(line.slice(5).trim())
        }
        const raw = dataLines.join('\n')
        if (!raw) continue
        let data = raw
        try { data = JSON.parse(raw) } catch {}
        onEvent?.({ event, data })
      }
    }
  } catch (error) {
    if (error.name !== 'AbortError') onError?.(error)
  }
}
