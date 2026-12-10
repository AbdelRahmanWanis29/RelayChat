import { compactCodec } from './protocols/compactCodec'
import { jsonCodec } from './protocols/jsonCodec'

export function openRelay(mode) {
  const codec = mode === 'compact' ? compactCodec : jsonCodec
  const url = new URL('/ws', window.location.href)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  return { socket: new WebSocket(url, codec.name), codec }
}
