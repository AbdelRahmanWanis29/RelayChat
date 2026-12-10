import { useEffect, useState } from 'react'
import { ChatWindow } from '../components/ChatWindow'
import { Sidebar } from '../components/Sidebar'
import { GroupDialog } from '../components/GroupDialog'
import { useConversations } from '../hooks/useConversations'
import { markRead, unreadMessages } from '../services/messages'

const mobileLayout = '(max-width: 680px)'

export function ChatPage({ user, themeControl, onLogout, onAuthLost }) {
  const [active, setActive] = useState(null)
  const [panel, setPanel] = useState(null)
  const [mobile, setMobile] = useState(() => matchMedia(mobileLayout).matches)
  const [dialog, setDialog] = useState(null)
  const [mode, setMode] = useState(() => localStorage.getItem('relaychat-protocol') === 'compact' ? 'compact' : 'json')
  const readKey = 'relaychat-read-' + user.id
  const [read, setRead] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem(readKey)) ?? {}
    } catch {
      return {}
    }
  })
  const [visible, setVisible] = useState(() => document.visibilityState === 'visible')
  const chat = useConversations(user, mode, onAuthLost)
  const activeLog = chat.logs[active]

  useEffect(() => {
    const query = matchMedia(mobileLayout)
    const resize = event => setMobile(event.matches)
    query.addEventListener('change', resize)
    return () => query.removeEventListener('change', resize)
  }, [])

  useEffect(() => {
    const onVisibility = () => setVisible(document.visibilityState === 'visible')
    document.addEventListener('visibilitychange', onVisibility)
    return () => document.removeEventListener('visibilitychange', onVisibility)
  }, [])

  useEffect(() => {
    if (!visible || active === null || !activeLog) return
    setRead(previous => {
      const marker = markRead(previous[active], activeLog)
      return marker === previous[active] ? previous : { ...previous, [active]: marker }
    })
  }, [active, activeLog, visible])

  useEffect(() => {
    try {
      localStorage.setItem(readKey, JSON.stringify(read))
    } catch {}
  }, [readKey, read])

  const items = Object.values(chat.conversations).map(item => {
    const messages = Array.from(chat.logs[item.id]?.bySequence.values() || []).sort((a, b) => a.sequence - b.sequence)
    const title = item.kind === 'GROUP' ? item.name : item.members.find(person => person.id !== user.id).displayName
    const pending = chat.pending.filter(message => message.conversationId === item.id)
    const unread = item.id === active && visible ? [] : unreadMessages(messages, read[item.id], user.id)
    return { ...item, messages, title, pending, unread: unread.length, firstUnread: unread[0]?.sequence,
      last: pending.at(-1) ?? messages.at(-1) }
  }).sort((a, b) => (b.last?.sentAt ?? 0) - (a.last?.sentAt ?? 0) || b.id - a.id)
  const current = items.find(item => item.id === panel?.id)
  const open = active !== null && Boolean(current)

  function select(id) {
    if (active === id) return
    const firstUnread = items.find(item => item.id === id)?.firstUnread
    setPanel(previous => ({ id, firstUnread, visit: (previous?.visit ?? 0) + 1 }))
    setActive(id)
  }

  function close() {
    setActive(null)
    requestAnimationFrame(() => document.querySelector(`[data-thread="${active}"]`)?.focus({ preventScroll: true }))
  }

  return <main className={'workspace ' + (open ? 'has-chat' : '')}>
    <Sidebar user={user} items={items} active={active} hiddenOnMobile={mobile && open}
      themeControl={themeControl} status={chat.status} mode={mode} onMode={next => {
      localStorage.setItem('relaychat-protocol', next)
      setMode(next)
    }} onSelect={select} onNew={() => setDialog('direct')} onGroup={() => setDialog('group')}
      onLogout={() => onLogout().catch(error => chat.setError(error.message))} />
    <div className="chat-stage">
      <div className="chat-placeholder" inert={open}><ChatWindow onNew={() => setDialog('direct')} /></div>
      <div className="chat-pane" inert={!open}>
        {current && <ChatWindow key={panel.visit} conversation={current} user={user} status={chat.status}
          open={open} firstUnread={panel.firstUnread} typing={chat.typing} sendTyping={chat.sendTyping}
          onSend={chat.queueMessage} onBack={close} />}
      </div>
    </div>
    {chat.error && <div className="notice" role="alert">{chat.error}
      <button type="button" aria-label="Dismiss error" onClick={() => chat.setError('')}>×</button></div>}
    {dialog && <GroupDialog group={dialog === 'group'} onClose={() => setDialog(null)}
      onDirect={async id => select((await chat.direct(id)).id)}
      onGroup={async (name, ids) => select((await chat.group(name, ids)).id)} />}
  </main>
}
