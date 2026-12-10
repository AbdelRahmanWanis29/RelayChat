import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { Avatar } from './Avatar'
import { ConnectionStatus, PeerPresence } from './ConnectionStatus'
import { MessageBubble } from './MessageBubble'
import { MessageInput } from './MessageInput'

const day = new Intl.DateTimeFormat(undefined, { month: 'long', day: 'numeric', year: 'numeric' })

export function ChatWindow(props) {
  if (props.conversation) return <ConversationView {...props} />
  return <section className="empty-chat" aria-label="Chat">
    <span className="empty-mark" aria-hidden="true"><i /><i /><i /></span>
    <h1>Pick a conversation</h1>
    <p>Start a chat with someone on this server.</p>
    <button className="primary" type="button" onClick={props.onNew}>New chat</button>
  </section>
}

function ConversationView({ conversation, user, status, open, firstUnread, typing, sendTyping, onSend, onBack }) {
  const scroll = useRef(null)
  const heading = useRef(null)
  const divider = useRef(null)
  const placed = useRef(false)
  const follow = useRef(firstUnread == null)
  const [reply, setReply] = useState(null)
  const { id, messages, pending, members } = conversation
  const grouped = conversation.kind === 'GROUP'

  useLayoutEffect(() => {
    if (divider.current && !placed.current) {
      scroll.current.scrollTop = divider.current.offsetTop - 12
      placed.current = true
    } else if (follow.current) scroll.current.scrollTop = scroll.current.scrollHeight
  }, [messages.length, pending.length])

  useEffect(() => {
    if (open) heading.current?.focus({ preventScroll: true })
  }, [open])

  function jumpTo(sequence) {
    const target = scroll.current.querySelector(`[data-sequence="${sequence}"]`)
    if (!target) return
    target.focus({ preventScroll: true })
    const behavior = matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth'
    scroll.current.scrollTo({ top: target.offsetTop - 12, behavior })
  }

  const participants = new Map(members.map(person => [person.id, person.displayName]))
  const peer = members.find(person => person.id !== user.id)
  const originals = new Map(messages.map(message => [message.sequence, message]))
  const authorOf = message => message.senderId === user.id ? 'You' : participants.get(message.senderId)
  const names = (open && status === 'online' ? typing : [])
    .filter(person => person.conversationId === id && participants.has(person.userId))
    .map(person => participants.get(person.userId))
  const typingLabel = names.length === 1 ? `${names[0]} is typing`
    : `${names.slice(0, 2).join(' and ')}${names.length > 2 ? ' and others' : ''} are typing`
  const timeline = [...messages.map(message => ({ message, queued: false })), ...pending.map(message => ({ message, queued: true }))]
  return <section className="chat" aria-label={conversation.title}>
    <header className="chat-header">
      <button type="button" className="back-button" aria-label="Back to conversations" onClick={onBack}>←</button>
      <Avatar name={conversation.title} id={conversation.id} group={grouped} />
      <div className="chat-heading"><h1 ref={heading} tabIndex={-1}>{conversation.title}</h1><p>{grouped ? members.length + ' members' : '@' + peer?.username}</p></div>
      {status === 'online' && !grouped && open
        ? <PeerPresence conversationId={id} peerId={peer.id} />
        : <ConnectionStatus status={status} own />}
    </header>
    <div ref={scroll} className="message-list" role="log" aria-label="Messages" onScroll={event => {
      const node = event.currentTarget
      follow.current = node.scrollHeight - node.scrollTop - node.clientHeight < 90
    }}>
      {timeline.length === 0 && <div className="thread-empty">No messages yet.</div>}
      {timeline.map(({ message, queued }, index) => {
        const date = day.format(message.sentAt)
        const newDay = index === 0 || day.format(timeline[index - 1].message.sentAt) !== date
        const original = originals.get(message.replyTo)
        return <div key={queued ? 'queued-' + message.clientId : message.id}
          data-sequence={message.sequence} tabIndex={queued ? undefined : -1}>
          {newDay && <div className="date-divider"><span>{date}</span></div>}
          {!queued && message.sequence === firstUnread && <div ref={divider} className="unread-divider">New messages</div>}
          <MessageBubble message={message} author={authorOf(message)} own={message.senderId === user.id} group={grouped}
            pending={queued} original={original} originalAuthor={original && authorOf(original)}
            onJump={jumpTo} onReply={() => setReply(message)} />
        </div>
      })}
    </div>
    <div className="chat-footer">
      <div className="typing-line" role="status" aria-live="polite">
        {names.length > 0 && <><span className="typing-dots" aria-hidden="true"><i /><i /><i /></span>{typingLabel}</>}
      </div>
      <MessageInput status={status} reply={reply} replyAuthor={reply && authorOf(reply)} onCancelReply={() => setReply(null)}
        onTyping={active => sendTyping(id, active)} onSend={content => {
          if (!onSend(id, content, reply?.sequence)) return false
          follow.current = true
          setReply(null)
          return true
        }} />
    </div>
  </section>
}
