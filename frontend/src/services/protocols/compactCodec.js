const encoder = new TextEncoder()
const decoder = new TextDecoder('utf-8', { fatal: true, ignoreBOM: true })

function pack(value) {
  const bytes = encoder.encode(value)
  return btoa(String.fromCharCode(...bytes)).replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '')
}

function unpack(value) {
  if (!/^[A-Za-z0-9_-]*$/.test(value)) throw new Error('Invalid compact text')
  const bytes = Uint8Array.from(atob(value.replaceAll('-', '+').replaceAll('_', '/')), ch => ch.charCodeAt(0))
  const text = decoder.decode(bytes)
  if (pack(text) !== value) throw new Error('Invalid compact text')
  return text
}

export const compactCodec = {
  name: 'relay-compact',
  encode(event) {
    switch (event.type) {
      case 'SEND': {
        const fields = ['S', event.clientId, event.conversationId, pack(event.content)]
        if (event.replyTo != null) fields.push(event.replyTo)
        return fields.join('|')
      }
      case 'TYPING': return ['T', event.conversationId, event.active ? '1' : '0'].join('|')
      case 'SYNC': return ['Y', event.conversationId, event.after].join('|')
      case 'PING': return 'P'
      default: throw new Error('Unknown compact command')
    }
  },
  decode(frame) {
    const [code, ...fields] = frame.split('|')
    switch (code) {
      case 'M':
      case 'A': {
        if (fields.length !== 7 && fields.length !== 8) break
        const [id, conversationId, senderId, clientId, sequence, sentAt, content, replyTo] = fields
        return {
          type: code === 'M' ? 'MESSAGE' : 'ACK',
          message: { id: +id, conversationId: +conversationId, senderId: +senderId,
            clientId, sequence: +sequence, sentAt: +sentAt, content: unpack(content),
            ...(replyTo === undefined ? {} : { replyTo: +replyTo }) }
        }
      }
      case 'T':
        if (fields.length !== 3 || !['0', '1'].includes(fields[2])) break
        return { type: 'TYPING', conversationId: +fields[0], userId: +fields[1], active: fields[2] === '1' }
      case 'Z':
        if (fields.length !== 3) break
        return { type: 'SYNCED', conversationId: +fields[0], cursor: +fields[1], more: fields[2] === '1' }
      case 'C':
        if (fields.length !== 1) break
        return { type: 'CONVERSATION', conversationId: +fields[0] }
      case 'O':
        if (fields.length) break
        return { type: 'PONG' }
      case 'E':
        if (fields.length !== 3) break
        return { type: 'ERROR', code: fields[0], clientId: fields[1] || null, detail: unpack(fields[2]) }
    }
    throw new Error('Invalid compact event')
  }
}
