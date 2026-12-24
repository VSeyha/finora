export default defineNuxtRouteMiddleware(async (to) => {
  // Let the browser hydrate so HttpOnly refresh cookies are sent to the API on hard reload
  if (import.meta.server) return

  const auth = useAuthStore()
  if (!auth.isAuthenticated) {
    const restored = await auth.refreshSession()
    if (!restored && !to.path.startsWith('/auth')) {
      return navigateTo('/auth/login')
    }
  }
})
