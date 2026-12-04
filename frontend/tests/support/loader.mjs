// Giả lập cách Vite resolve: alias `@/` → src, import không đuôi → `.js`; axios thật → fakeApi.
const SRC = new URL('../../src/', import.meta.url)
const FAKE_API = new URL('./fakeApi.js', import.meta.url).href

export async function resolve(specifier, context, next) {
  if (specifier.startsWith('@/')) specifier = new URL(specifier.slice(2), SRC).href
  const fromSrc = context.parentURL?.startsWith(SRC.href)
  const isPath = specifier.startsWith(SRC.href) || (fromSrc && specifier.startsWith('.'))
  if (isPath && !/\.[a-z]+$/i.test(specifier)) specifier += '.js'
  const result = await next(specifier, context)
  if (result.url.endsWith('/src/api/axios.js')) return { ...result, url: FAKE_API }
  return result
}
