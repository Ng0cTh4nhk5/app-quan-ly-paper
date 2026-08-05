/**
 * tamung.js — API client cho module Tạm ứng kinh phí (1A).
 * Mọi HTTP call phải đi qua axios instance (không dùng fetch trực tiếp).
 */
import api from './axios'

export const tamungApi = {
  /** Danh sách đợt tạm ứng của 1 đề tài */
  list:   (topicId)           => api.get(`/topics/${topicId}/advances`),

  /** GV tạo đề nghị tạm ứng: { amount, purpose } */
  create: (topicId, data)     => api.post(`/topics/${topicId}/advances`, data),

  /** KE_TOAN duyệt/từ chối: { decision, feedback } */
  review: (advanceId, data)   => api.patch(`/advances/${advanceId}/review`, data),
}
