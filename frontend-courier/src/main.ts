import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import { http } from './api/http'
import { installMock } from './mock/adapter'
import './styles/main.css'

// Offline demo mode: no backend required, see .env.development
if (import.meta.env.VITE_USE_MOCK === 'true') {
  installMock(http)
  console.info('[courier] mock adapter enabled')
}

const app = createApp(App)

for (const [name, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(name, component)
}

app.use(ElementPlus)
app.use(router)
app.mount('#app')
