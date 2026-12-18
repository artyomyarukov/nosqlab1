import { useEffect, useState } from 'react'
import { Activity, AlertCircle, ArrowLeft, ArrowRight, LoaderCircle, Search } from 'lucide-react'
import { api } from './api'
import './events.css'

const EVENT_TYPES = {
  TICKET_CREATED: 'Обращение создано',
  TICKET_STATUS_UPDATED: 'Статус обращения изменён',
  USER_PROFILE_UPDATED: 'Профиль пользователя изменён',
  NOTIFICATION_SENT: 'Уведомление отправлено',
  TICKET_CREATION_FAILED: 'Ошибка создания обращения',
  TICKET_UPDATE_FAILED: 'Ошибка изменения обращения',
  USER_PROFILE_UPDATE_FAILED: 'Ошибка изменения профиля',
  NOTIFICATION_FAILED: 'Ошибка отправки уведомления',
}
const OBJECT_TYPES = { TICKET: 'Обращение', USER: 'Пользователь' }

function monday(value) {
  const date = new Date(value + 'T00:00:00Z')
  date.setUTCDate(date.getUTCDate() - (date.getUTCDay() + 6) % 7)
  return date.toISOString().slice(0, 10)
}

function formatTime(value) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return 'Время не указано'
  return new Intl.DateTimeFormat('ru-RU', {
    timeZone: 'UTC', day: '2-digit', month: 'short', year: 'numeric',
    hour: '2-digit', minute: '2-digit', second: '2-digit',
  }).format(date)
}

export default function EventsPanel() {
  const [filters, setFilters] = useState({
    mode: 'level', objectType: 'TICKET', objectId: '', eventType: 'TICKET_CREATED',
    level: 'INFO', weekStart: monday(new Date().toISOString().slice(0, 10)),
  })
  const [query, setQuery] = useState(null)
  const [events, setEvents] = useState([])
  const [nextCursor, setNextCursor] = useState(null)
  const [pageNumber, setPageNumber] = useState(0)
  const [pageCursors, setPageCursors] = useState([null])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [objects, setObjects] = useState([])
  const [objectHint, setObjectHint] = useState('')

  useEffect(() => {
    setObjects([])
    setObjectHint('')
    if (filters.mode !== 'object') return
    const controller = new AbortController()
    setObjectHint('Загружаем список объектов…')
    const request = filters.objectType === 'TICKET' ? api.getTickets : api.users
    request(controller.signal)
      .then((items) => {
        if (controller.signal.aborted) return
        setObjects(items.map((item) => ({
          id: String(item._id ?? item.id),
          label: item.title || item.fullName || item.username || 'Без названия',
        })))
        setObjectHint('Выберите объект из списка подсказок или вставьте его ID.')
      })
      .catch(() => {
        if (!controller.signal.aborted) setObjectHint('Список объектов недоступен. Можно вставить ID вручную.')
      })
    return () => controller.abort()
  }, [filters.mode, filters.objectType])

  useEffect(() => {
    if (!query) return
    const controller = new AbortController()
    setLoading(true)
    setError('')
    api.events(query.filters.mode, query.filters, query.cursor, controller.signal)
      .then((page) => {
        if (controller.signal.aborted) return
        if (!Array.isArray(page?.events)) throw new Error('Сервис вернул некорректный список событий')
        setEvents(page.events)
        setPageNumber(query.pageNumber)
        setPageCursors((current) => [...current.slice(0, query.pageNumber + 1), page.nextCursor || null])
        setNextCursor(page.nextCursor || null)
      })
      .catch((failure) => {
        if (!controller.signal.aborted) setError(failure.message || 'Не удалось загрузить события')
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [query])

  function change(name, value) {
    setFilters((current) => ({ ...current, [name]: value, ...(name === 'objectType' ? { objectId: '' } : {}) }))
    setQuery(null)
    setEvents([])
    setNextCursor(null)
    setPageNumber(0)
    setPageCursors([null])
    setError('')
    setLoading(false)
  }

  function search(event) {
    event.preventDefault()
    const selected = { ...filters, objectId: filters.objectId.trim(), weekStart: monday(filters.weekStart) }
    setFilters(selected)
    setEvents([])
    setNextCursor(null)
    setPageNumber(0)
    setPageCursors([null])
    setQuery({ filters: selected, cursor: null, pageNumber: 0 })
  }

  return (
    <section className="events-panel">
      <div className="hero-strip">
        <div>
          <h1>События системы</h1>
          <p>Изменения обращений и профилей, уведомления и ошибки приложения.</p>
        </div>
      </div>

      <form className="card events-filters" onSubmit={search}>
        <div className="events-modes" role="group" aria-label="Способ поиска событий">
          {[['object', 'По объекту'], ['type', 'По типу события'], ['level', 'По уровню']].map(([mode, label]) => (
            <button key={mode} type="button" aria-pressed={filters.mode === mode}
              className={filters.mode === mode ? 'active' : ''} onClick={() => change('mode', mode)}>{label}</button>
          ))}
        </div>
        <div className="events-fields">
          {filters.mode === 'object' && <>
            <label>Объект<select value={filters.objectType} onChange={(e) => change('objectType', e.target.value)}>
              {Object.entries(OBJECT_TYPES).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select></label>
            <label className="events-object-id">ID объекта<input required list="event-object-options" value={filters.objectId}
              onChange={(e) => change('objectId', e.target.value)} placeholder="Выберите объект или вставьте ID" />
            </label>
            <datalist id="event-object-options">{objects.map((object) => <option key={object.id} value={object.id}>{object.label}</option>)}</datalist>
          </>}
          {filters.mode === 'type' && <label className="events-type">Тип события<select value={filters.eventType}
            onChange={(e) => change('eventType', e.target.value)}>
            {Object.entries(EVENT_TYPES).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select></label>}
          {filters.mode === 'level' && <label>Уровень<select value={filters.level} onChange={(e) => change('level', e.target.value)}>
            <option value="INFO">INFO — информация</option><option value="WARN">WARN — предупреждения</option>
            <option value="ERROR">ERROR — ошибки</option>
          </select></label>}
          <label>Дата в нужной неделе<input type="date" required value={filters.weekStart}
            onChange={(e) => change('weekStart', e.target.value)} /></label>
          <button className="button primary" type="submit" disabled={loading}>
            {loading ? <LoaderCircle size={16} className="spin" /> : <Search size={16} />} Показать
          </button>
        </div>
        {filters.mode === 'object' && objectHint && <p className="events-week-note" role="status">{objectHint}</p>}
        <p className="events-week-note">Неделя начинается в понедельник. Даты и время отображаются по UTC.</p>
      </form>

      <div className="card events-results" aria-busy={loading}>
        <div className="events-results-heading">
          <h2>Журнал событий</h2>
          {query && <span>Неделя с {query.filters.weekStart} · На странице {events.length}</span>}
        </div>
        {error && <div className="events-error" role="alert"><AlertCircle size={18} /><span>{error}</span>
          <button type="button" className="button ghost" onClick={() => setQuery({ ...query })}>Повторить</button>
        </div>}
        {!events.length && !loading && !error && <div className="empty-state events-empty">
          <Activity size={28} />
          <strong>{query ? 'За выбранную неделю событий нет' : 'Выберите параметры поиска'}</strong>
          <p>{query ? 'Попробуйте другую неделю или измените фильтр.' : 'Найдите события объекта, операции определённого типа или ошибки.'}</p>
        </div>}
        {events.length > 0 && <div className="events-table-wrap"><table className="events-table">
          <thead><tr><th>Время · UTC</th><th>Уровень</th><th>Событие</th><th>Объект</th><th>Описание</th></tr></thead>
          <tbody>{events.map((event) => <tr key={event.eventId}>
            <td><time dateTime={event.occurredAt}>{formatTime(event.occurredAt)}</time></td>
            <td><span className={'event-level event-level-' + event.level?.toLowerCase()}>{event.level}</span></td>
            <td><strong>{EVENT_TYPES[event.eventType] || event.eventType}</strong><code>{event.eventType}</code></td>
            <td><span>{OBJECT_TYPES[event.objectType] || event.objectType}</span><code>{event.objectId}</code></td>
            <td className="events-message">{event.message || '—'}</td>
          </tr>)}</tbody>
        </table></div>}
        {loading && <div className="events-loading" role="status"><LoaderCircle size={19} className="spin" /> Загружаем события…</div>}
        {query && !error && (events.length > 0 || pageNumber > 0) && <nav className="events-footer" aria-label="Страницы событий">
          <button type="button" className="button ghost" disabled={loading || pageNumber === 0}
            onClick={() => setQuery({ filters: query.filters, cursor: pageCursors[pageNumber - 1], pageNumber: pageNumber - 1 })}>
            <ArrowLeft size={16} /> Назад
          </button>
          <span aria-live="polite">Страница {pageNumber + 1}</span>
          <button type="button" className="button ghost" disabled={loading || !nextCursor}
            onClick={() => setQuery({ filters: query.filters, cursor: nextCursor, pageNumber: pageNumber + 1 })}>
            Далее <ArrowRight size={16} />
          </button>
        </nav>}
      </div>
    </section>
  )
}
