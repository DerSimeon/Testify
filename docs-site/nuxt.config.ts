export default defineNuxtConfig({
  extends: ['docus'],
  compatibilityDate: '2026-06-01',
  site: {
    name: 'Testify',
    url: 'https://testify.simeon.lol'
  },
  llms: {
    domain: 'https://testify.simeon.lol'
  },
  robots: {
    robotsTxt: false
  },
  routeRules: {
    '/': {
      redirect: '/introduction'
    }
  },
  nitro: {
    prerender: {
      routes: ['/introduction']
    }
  },
  css: ['~/assets/css/testify.css'],
  app: {
    baseURL: '/',
    head: {
      title: 'Testify',
      meta: [
        {
          name: 'description',
          content: 'Kotlin/JVM testing toolkit for Minecraft Java plugin developers.'
        }
      ]
    }
  }
})
