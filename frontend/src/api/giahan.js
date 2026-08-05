import api from './axios'

export const giahanApi = {
  list:   (topicId)       => api.get(`/topics/${topicId}/extensions`),
  create: (topicId, data) => api.post(`/topics/${topicId}/extensions`, data),
  review: (extId, data)   => api.patch(`/extensions/${extId}/review`, data),
  bulk:   (data)          => api.post('/extensions/bulk', data),
  listPending: ()         => api.get('/extensions', { params: { status: 'PENDING' } }),
}
