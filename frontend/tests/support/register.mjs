// Cho phép test node import store/trang như Vite: alias `@/` → src, và thay axios thật bằng fakeApi.
import { register } from 'node:module'

register('./loader.mjs', import.meta.url)
