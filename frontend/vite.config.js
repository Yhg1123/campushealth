import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
export default defineConfig({ plugins: [vue()], base: './', server: { strictPort: true,proxy:{'/api':{target:'http://127.0.0.1:'+(process.env.CAMPUS_API_PORT||8080),changeOrigin:false}} }, build: { target: 'es2020' } })
