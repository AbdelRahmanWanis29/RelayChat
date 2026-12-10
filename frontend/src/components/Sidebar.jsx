import { Avatar } from './Avatar'
import { Brand } from './Brand'
import { ConnectionStatus } from './ConnectionStatus'

export function Sidebar({ user, items, active, hiddenOnMobile, themeControl, mode, status, onMode, onSelect, onNew, onGroup, onLogout }) {
  return <aside className="sidebar" inert={hiddenOnMobile}>
    <div className="sidebar-top">
      <Brand />
      <ConnectionStatus status={status} />
    </div>
    <div className="sidebar-actions">
      <button type="button" className="compose-button" onClick={onNew}><span aria-hidden="true">＋</span> New chat</button>
      <button type="button" className="group-button" onClick={onGroup}>New group</button>
    </div>
    <nav className="threads" aria-label="Conversations">
      <h2>Conversations</h2>
      {items.length === 0 && <p className="no-threads">No conversations yet.</p>}
      {items.map(({ id, title, kind, last, unread }) => <button className={'thread ' + (id === active ? 'selected' : '')}
          aria-current={id === active ? 'true' : undefined} data-thread={id} key={id} type="button" onClick={() => onSelect(id)}>
        <Avatar name={title} id={id} group={kind === 'GROUP'} />
        <span className="thread-text"><strong>{title}</strong><small>{last?.content ?? (kind === 'GROUP' ? 'Group chat' : 'Direct chat')}</small></span>
        {unread > 0 && <>
          <span className="thread-unread" aria-hidden="true">{unread > 99 ? '99+' : unread}</span>
          <span className="sr-only">{unread} unread {unread === 1 ? 'message' : 'messages'}</span>
        </>}
      </button>)}
    </nav>
    <div className="sidebar-bottom">
      <div className="sidebar-settings">
        <label htmlFor="protocol">Protocol</label>
        <select id="protocol" value={mode} onChange={event => onMode(event.target.value)}>
          <option value="json">JSON</option>
          <option value="compact">Compact text</option>
        </select>
        <a href="/?view=metrics" target="_blank" rel="noreferrer">Server metrics ↗</a>
        {themeControl}
      </div>
      <div className="account">
        <Avatar name={user.displayName} id={user.id} />
        <span className="thread-text"><strong>{user.displayName}</strong><small>@{user.username}</small></span>
        <button type="button" onClick={onLogout}>Sign out</button>
      </div>
    </div>
  </aside>
}
