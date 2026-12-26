import { useCallback, useState } from 'react'

export type Note = { text: string; bad?: boolean }

/** One status line per screen, and a helper that reports how a piece of work ended. */
export function useNotice() {
  const [note, setNote] = useState<Note>()
  const run = useCallback(async (work: () => Promise<unknown>, ok?: string) => {
    try {
      await work()
      setNote(ok ? { text: ok } : undefined)
    } catch (e) {
      setNote({ text: (e as Error).message, bad: true })
    }
  }, [])
  const view = note && <p className={`notice ${note.bad ? 'bad' : 'good'}`} role="status">{note.text}</p>
  return { run, view }
}
