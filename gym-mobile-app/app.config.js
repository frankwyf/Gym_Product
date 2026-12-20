const { isIP } = require('node:net')

module.exports = ({ config }) => {
  if (process.env.APP_ENV === 'production') {
    const value = process.env.EXPO_PUBLIC_API_URL
    let url
    try {
      url = new URL(value)
    } catch {
      throw new Error('Production builds require EXPO_PUBLIC_API_URL')
    }
    const host = url.hostname.toLowerCase()
    if (url.protocol !== 'https:' || url.username || url.password || url.search || url.hash ||
        isIP(host) || host.includes(':') || !host.includes('.') ||
        /(?:^|[.])(localhost|local|internal)$/.test(host)) {
      throw new Error('Production API must use a public HTTPS DNS name without credentials, query or fragment')
    }
  }
  return config
}
