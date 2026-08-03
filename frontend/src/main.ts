import { createApp } from 'vue'
import App from './app/App.vue'
import { router } from './app/router'
import { setUnauthorizedHandler } from './services/httpClient'
import { authStore } from './stores/authStore'
import './styles/main.css'

setUnauthorizedHandler(() => {
  authStore.logoutLocal()
  if (router.currentRoute.value.name !== 'login') {
    void router.replace({
      name: 'login',
      query: { redirect: router.currentRoute.value.fullPath },
    })
  }
})

createApp(App).use(router).mount('#app')
