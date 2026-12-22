// 【前端】【项目构建】配置 Vite 编译 Vue 组件与前端构建选项。
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
export default defineConfig({
  plugins: [vue()],
  base: './',
  server: {
    strictPort: true,
    proxy: { '/api': { target: 'http://127.0.0.1:' + (process.env.CAMPUS_API_PORT || 8080), changeOrigin: false } }
  },
  build: {
    target: 'es2020',
    // 【前端】【健康画像】渲染引擎与模型加载器按需下载，业务组件改动时复用浏览器中的引擎文件。
    rolldownOptions: {
      output: {
        codeSplitting: {
          groups: [
            { name: 'three-core', test: /[\\/]three[\\/]build[\\/]three\.core\.js$/ },
            { name: 'three-renderer', test: /[\\/]three[\\/]build[\\/]three\.module\.js$/ }
          ]
        }
      }
    }
  }
})
