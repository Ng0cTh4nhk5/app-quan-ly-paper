import api from './axios'

// Research Programs
export const researchProgramsApi = {
  list: () => api.get('/admin/research-programs'),
  create: (data) => api.post('/admin/research-programs', data),
  update: (id, data) => api.put(`/admin/research-programs/${id}`, data),
  delete: (id) => api.delete(`/admin/research-programs/${id}`)
}

// Templates
export const templatesApi = {
  list: () => api.get('/admin/templates'),
  upload: (formData, onUploadProgress) =>
    api.post('/admin/templates', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
      onUploadProgress
    })
}

// Document Requirements
export const documentRequirementsApi = {
  list: (programId) => api.get(`/admin/research-programs/${programId}/document-requirements`),
  create: (programId, data) => api.post(`/admin/research-programs/${programId}/document-requirements`, data),
  delete: (programId, requirementId) =>
    api.delete(`/admin/research-programs/${programId}/document-requirements/${requirementId}`)
}

// NCKH Cycles
export const nckhCyclesApi = {
  list: () => api.get('/admin/nckh-cycles'),
  create: (data) => api.post('/admin/nckh-cycles', data),
  get: (id) => api.get(`/admin/nckh-cycles/${id}`),
  open: (id) => api.patch(`/admin/nckh-cycles/${id}/open`),
  close: (id) => api.patch(`/admin/nckh-cycles/${id}/close`),
  stats: (id) => api.get(`/admin/nckh-cycles/${id}/stats`)
}

// System Config
export const systemConfigApi = {
  get: (cycleId) => api.get(`/admin/nckh-cycles/${cycleId}/system-config`),
  update: (cycleId, configs) => api.put(`/admin/nckh-cycles/${cycleId}/system-config`, configs)
}

// Dashboard Stats
export const dashboardApi = {
  stats: () => api.get('/admin/dashboard/stats')
}

export default {
  researchPrograms: researchProgramsApi,
  templates: templatesApi,
  documentRequirements: documentRequirementsApi,
  nckhCycles: nckhCyclesApi,
  systemConfig: systemConfigApi,
  dashboard: dashboardApi
}
