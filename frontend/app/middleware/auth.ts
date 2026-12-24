export default defineNuxtRouteMiddleware(async (to) => {
  const auth = useAuthStore()
  if (!auth.isAuthenticated) {
    const restored = await auth.refreshSession()
    if (!restored && !to.path.startsWith('/auth')) {
      return navigateTo('/auth/login')
    }
  }
})
