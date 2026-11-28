const { defineConfig } = require('@vue/cli-service')

module.exports = defineConfig({
  devServer: {
    port: 8080,
    proxy: {
      '^/hotels': {
        target: 'http://localhost:8083',
        changeOrigin: true
      }
    }
  }
})
