import { createContext, useContext } from 'react'
import type { Me } from './api'

export type Session = { me: Me; productName: string; reload: () => Promise<void>; can: (p: string) => boolean }
export const SessionContext = createContext<Session | null>(null)
export const useSession = () => useContext(SessionContext)!
