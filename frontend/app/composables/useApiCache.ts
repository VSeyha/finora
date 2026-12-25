interface CacheEntry<T = any> {
  data: T
  fetchedAt: number
}

const store = new Map<string, CacheEntry>()

export function clearApiCache() {
  store.clear()
}

export function useApiCache() {
  const auth = useAuthStore()

  function scopedKey(key: string): string {
    const uid = auth.user?.id || 'anon'
    return `${uid}:${key}`
  }

  function getCached<T>(key: string, maxAgeMs = 180_000): T | undefined {
    if (!import.meta.client) return undefined
    const entry = store.get(scopedKey(key))
    if (!entry) return undefined
    if (Date.now() - entry.fetchedAt > maxAgeMs) {
      store.delete(scopedKey(key))
      return undefined
    }
    return entry.data as T
  }

  function setCached<T>(key: string, data: T) {
    if (!import.meta.client) return
    store.set(scopedKey(key), { data, fetchedAt: Date.now() })
  }

  function invalidate(prefixes?: string | string[]) {
    if (!import.meta.client) return
    if (!prefixes) {
      store.clear()
      return
    }
    const uid = auth.user?.id || 'anon'
    const list = Array.isArray(prefixes) ? prefixes : [prefixes]
    for (const key of store.keys()) {
      for (const prefix of list) {
        if (key.startsWith(`${uid}:${prefix}`)) {
          store.delete(key)
          break
        }
      }
    }
  }

  return {
    getCached,
    setCached,
    invalidate,
    clearAll: clearApiCache,
  }
}
