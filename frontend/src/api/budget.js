import api from './axios'

export const budgetApi = {
  listAdjustments: (topicId) => api.get(`/topics/${topicId}/budget-adjustments`),
  createAdjustment: (topicId, data) => api.post(`/topics/${topicId}/budget-adjustments`, data),
  withdrawAdjustment: (adjId) => api.delete(`/budget-adjustments/${adjId}`),
  reviewAdjustment: (adjId, data) => api.patch(`/budget-adjustments/${adjId}/review`, data),
}
