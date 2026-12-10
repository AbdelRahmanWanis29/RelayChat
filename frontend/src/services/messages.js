export function mergeMessage(state, message) {
  if (state.bySequence.has(message.sequence)) return state
  const bySequence = new Map(state.bySequence).set(message.sequence, message)
  let cursor = state.cursor
  while (bySequence.has(cursor + 1)) cursor++
  return { bySequence, cursor }
}

export function markRead(previous, log) {
  const through = Math.max(previous?.through ?? 0, log.cursor)
  const later = new Set(previous?.later)
  for (const sequence of log.bySequence.keys()) {
    if (sequence > through) later.add(sequence)
  }
  const remaining = [...later].filter(sequence => sequence > through)
  if (previous?.through === through && previous.later?.length === remaining.length) return previous
  return { through, later: remaining }
}

export function unreadMessages(messages, marker, userId) {
  const through = marker?.through ?? 0
  const later = new Set(marker?.later)
  return messages.filter(message =>
    message.senderId !== userId && message.sequence > through && !later.has(message.sequence))
}

export function newClientId() {
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  bytes[6] = (bytes[6] & 15) | 64
  bytes[8] = (bytes[8] & 63) | 128
  const hex = Array.from(bytes, byte => byte.toString(16).padStart(2, '0')).join('')
  return [hex.slice(0, 8), hex.slice(8, 12), hex.slice(12, 16), hex.slice(16, 20), hex.slice(20)].join('-')
}

export function readOutbox(key) {
  try {
    return JSON.parse(localStorage.getItem(key)) ?? []
  } catch {
    return []
  }
}
