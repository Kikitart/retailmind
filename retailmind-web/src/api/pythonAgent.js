import agentRequest from '@/utils/agentRequest'

export const pythonAgentApi = {
  health: () => agentRequest.get('/health', { silent: true }),
  chat: data => agentRequest.post('/api/v1/agent/chat', data),
  resume: (threadId, approved) => agentRequest.post(`/api/v1/agent/threads/${encodeURIComponent(threadId)}/resume`, { approved }),
  thread: (threadId, config = {}) => agentRequest.get(`/api/v1/agent/threads/${encodeURIComponent(threadId)}`, config),
  knowledgeStatus: () => agentRequest.get('/api/v1/knowledge/status', { silent: true }),
  reindexKnowledge: () => agentRequest.post('/api/v1/knowledge/reindex'),
}
