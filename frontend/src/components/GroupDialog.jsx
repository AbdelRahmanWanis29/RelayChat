import { useEffect, useRef, useState } from 'react'
import { api } from '../services/api'
import { Avatar } from './Avatar'

export function GroupDialog({ group, onClose, onDirect, onGroup }) {
  const dialog = useRef(null)
  const [people, setPeople] = useState([])
  const [search, setSearch] = useState('')
  const [selected, setSelected] = useState([])
  const [name, setName] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  useEffect(() => {
    dialog.current.showModal()
    let live = true
    api('/users').then(users => {
      if (live) setPeople(users)
    }).catch(error => {
      if (live) setError(error.message)
    }).finally(() => {
      if (live) setLoading(false)
    })
    return () => { live = false }
  }, [])

  async function submit(userId) {
    setBusy(true)
    setError('')
    try {
      if (group) await onGroup(name, selected)
      else await onDirect(userId)
      onClose()
    } catch (error) {
      setError(error.message)
      setBusy(false)
    }
  }

  const filtered = people.filter(person => (person.displayName + ' ' + person.username).toLowerCase().includes(search.toLowerCase()))
  return <dialog className="roster" ref={dialog} aria-labelledby="roster-title" onCancel={event => {
    event.preventDefault()
    if (!busy) onClose()
  }}>
    <form onSubmit={event => {
      event.preventDefault()
      if (group && name.trim() && selected.length >= 2 && !busy) submit()
    }}>
      <div className="dialog-heading"><h2 id="roster-title">{group ? 'New group' : 'New chat'}</h2>
        <button type="button" aria-label="Close" disabled={busy} onClick={onClose}>×</button></div>
      {group && <label>Group name<input value={name} maxLength={48} required onChange={event => setName(event.target.value)} /></label>}
      <label>Find people<input type="search" value={search} placeholder="Name or username" onChange={event => setSearch(event.target.value)} /></label>
      <div className="people">
        {loading && <p>Loading people…</p>}
        {!loading && filtered.length === 0 && <p>{search ? 'No matching people.' : 'No other accounts yet.'}</p>}
        {filtered.map(person => {
          const details = <><Avatar name={person.displayName} id={person.id} />
            <span className="thread-text"><strong>{person.displayName}</strong><small>@{person.username}</small></span></>
          return group ? <label className="person" key={person.id}>{details}
            <input type="checkbox" checked={selected.includes(person.id)} disabled={busy}
              onChange={event => setSelected(ids => event.target.checked ? [...ids, person.id] : ids.filter(id => id !== person.id))} />
          </label> : <button type="button" className="person" key={person.id} disabled={busy} onClick={() => submit(person.id)}>{details}<span aria-hidden="true">→</span></button>
        })}
      </div>
      {error && <p className="form-error" role="alert">{error}</p>}
      {group && <div className="dialog-footer"><small>{selected.length} selected · choose at least 2</small>
        <button type="submit" className="primary" disabled={busy || selected.length < 2 || !name.trim()}>Create group</button></div>}
    </form>
  </dialog>
}
