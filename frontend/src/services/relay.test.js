import { describe, expect, test } from 'vitest'
import { compactCodec } from './protocols/compactCodec'
import { jsonCodec } from './protocols/jsonCodec'
import { markRead, mergeMessage, newClientId, unreadMessages } from './messages'

const uuid = '70248d4e-7e80-4ced-9dbe-b89600d288fc'
const raw = '\uFEFFمرحبا "quote" {a|b} \\ literal \\n\nnew line\t🛜 '
const base64 = Buffer.from(raw).toString('base64url')

describe('wire formats', () => {
  test('JSON preserves exact text and boundaries', () => {
    const event = { type: 'SEND', clientId: uuid, conversationId: 2, content: raw }
    expect(jsonCodec.decode(jsonCodec.encode(event))).toEqual(event)
  })

  test('compact SEND and delivery preserve UTF-8, BOM and delimiters', () => {
    expect(compactCodec.encode({ type: 'SEND', clientId: uuid, conversationId: 2, content: raw }))
      .toBe('S|' + uuid + '|2|' + base64)
    expect(compactCodec.decode('M|17|2|3|' + uuid + '|1|123|' + base64).message.content).toBe(raw)
  })

  test('compact rejects invalid server frames', () => {
    expect(() => compactCodec.decode('O|extra')).toThrow()
    expect(() => compactCodec.decode('M|17|2|3|' + uuid + '|1|123|_w')).toThrow()
  })

  test('compact frames can carry reply references and transient typing', () => {
    expect(compactCodec.encode({ type: 'SEND', clientId: uuid, conversationId: 2, content: raw, replyTo: 6 }))
      .toBe('S|' + uuid + '|2|' + base64 + '|6')
    expect(compactCodec.decode('A|17|2|3|' + uuid + '|7|123|' + base64 + '|6').message.replyTo).toBe(6)
    expect(compactCodec.encode({ type: 'TYPING', conversationId: 2, active: true })).toBe('T|2|1')
    expect(compactCodec.decode('T|2|3|0')).toEqual({ type: 'TYPING', conversationId: 2, userId: 3, active: false })
  })
})

test('live and replay duplicates cannot move a cursor past a gap', () => {
  let log = mergeMessage({ bySequence: new Map(), cursor: 0 }, { sequence: 3, id: 13 })
  expect(log.cursor).toBe(0)
  log = mergeMessage(log, { sequence: 1, id: 11 })
  expect(log.cursor).toBe(1)
  expect(mergeMessage(log, { sequence: 3, id: 13 })).toBe(log)
  log = mergeMessage(log, { sequence: 2, id: 12 })
  expect(log.cursor).toBe(3)
  expect(log.bySequence.size).toBe(3)
})

test('client UUIDs work without a secure-context randomUUID API', () => {
  const first = newClientId()
  expect(first).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/)
  expect(newClientId()).not.toBe(first)
})

test('unread counts exclude the signed-in user and messages already read', () => {
  const received = { sequence: 1, senderId: 2 }
  const sent = { sequence: 2, senderId: 1 }
  const log = { cursor: 2, bySequence: new Map([[1, received], [2, sent]]) }
  expect(unreadMessages([received, sent], undefined, 1)).toEqual([received])

  const saved = JSON.parse(JSON.stringify(markRead(undefined, log)))
  expect(unreadMessages([received, sent], saved, 1)).toEqual([])
  expect(markRead(saved, log)).toBe(saved)
})

test('a late message behind one already seen can still be unread', () => {
  const third = { sequence: 3, senderId: 2 }
  let log = mergeMessage({ bySequence: new Map(), cursor: 0 }, third)
  const marker = markRead(undefined, log)
  log = mergeMessage(log, { sequence: 1, senderId: 1 })
  log = mergeMessage(log, { sequence: 2, senderId: 2 })
  expect(unreadMessages([...log.bySequence.values()], marker, 1).map(message => message.sequence)).toEqual([2])
  expect(markRead(marker, log)).toEqual({ through: 3, later: [] })
})
