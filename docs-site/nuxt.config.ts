export default defineNuxtConfig({
  extends: ['docus'],
  compatibilityDate: '2026-06-01',
  site: {
    name: 'Testify',
    url: 'https://dersimeon.github.io'
  },
  llms: {
    domain: 'https://dersimeon.github.io'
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
  vite: {
    build: {
      chunkSizeWarningLimit: 700,
      rollupOptions: {
        output: {
          manualChunks(id: string) {
            const normalizedId = id.replaceAll('\\', '/')

            if (!normalizedId.includes('/node_modules/')) {
              return undefined
            }

            if (
              normalizedId.includes('/fuse.js/') ||
              normalizedId.includes('/minisearch/')
            ) {
              return 'search-runtime'
            }

            if (
              normalizedId.includes('/@nuxt/ui/') ||
              normalizedId.includes('/@nuxt/icon/') ||
              normalizedId.includes('/@iconify/') ||
              normalizedId.includes('/reka-ui/') ||
              normalizedId.includes('/@floating-ui/') ||
              normalizedId.includes('/@internationalized/') ||
              normalizedId.includes('/tailwind-variants/') ||
              normalizedId.includes('/@vueuse/')
            ) {
              return 'ui-runtime'
            }

            if (
              normalizedId.includes('/shiki/') ||
              normalizedId.includes('/@shikijs/') ||
              normalizedId.includes('/micromark') ||
              normalizedId.includes('/mdast') ||
              normalizedId.includes('/hast') ||
              normalizedId.includes('/unified/') ||
              normalizedId.includes('/remark-') ||
              normalizedId.includes('/rehype-')
            ) {
              return 'markdown-runtime'
            }

            return undefined
          }
        }
      }
    }
  },
  app: {
    baseURL: '/Testify/',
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
