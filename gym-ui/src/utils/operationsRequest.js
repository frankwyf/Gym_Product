import axios from 'axios'
import { Message } from 'element-ui'
import { getToken } from '@/utils/auth'

// Only the configured GymMaster origin may receive an admin bearer token.
const client = axios.create({ timeout: 10000 })
client.interceptors.request.use(config => {
  const origin = new URL(process.env.VUE_APP_GYMMASTER_API || '')
  const loopback = ['localhost', '127.0.0.1', '[::1]'].includes(origin.hostname)
  if ((origin.protocol !== 'https:' && !(loopback && origin.protocol === 'http:')) ||
      origin.username || origin.password || origin.pathname !== '/' || origin.search || origin.hash ||
      !config.url.startsWith('/ops/v1/')) {
    return Promise.reject(new Error('Invalid operations endpoint configuration.'))
  }
  const token = getToken()
  if (!token) return Promise.reject(new Error('Admin login required.'))
  config.baseURL = origin.origin
  config.headers.Authorization = 'Bearer ' + token
  return config
})
client.interceptors.response.use(response => {
  if (response.data && response.data.code === 0) {
    const error = new Error(response.data.msg || 'Operation failed.')
    Message.error(error.message)
    return Promise.reject(error)
  }
  return response
}, error => {
  const status = error.response && error.response.status
  let message = 'Operations service unavailable.'
  if (status === 403) message = 'Permission denied.'
  if (status === 401) message = 'Admin session expired.'
  Message.error(message)
  return Promise.reject(error)
})
export default client
