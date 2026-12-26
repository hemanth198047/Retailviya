export type Spoken = { title?: string; sellingPrice?: string; mrp?: string; quantity?: string }

/** Reads “steel bottle price 450 MRP 500 quantity 6”. Anything before the first keyword is the name. */
export function parseSpoken(text: string): Spoken {
  const out: Spoken = {}
  const clean = text.replace(/(\d),(\d)/g, '$1$2').replace(/₹|\brupees?\b|\brs\.?(?=\s|$)/gi, ' ')
  const keys = /\b(selling price|price|m\.?\s?r\.?\s?p\.?|quantity|qty|stock)(?![a-z])\s*(?:is\s*)?(\d+(?:\.\d{1,2})?)?/gi
  let first = -1
  for (const m of clean.matchAll(keys)) {
    if (m[2] === undefined) continue
    if (first < 0) first = m.index
    const key = m[1].toLowerCase()
    if (key.endsWith('price')) out.sellingPrice = m[2]
    else if (key.startsWith('m')) out.mrp = m[2]
    else out.quantity = String(Math.round(Number(m[2])))
  }
  const title = (first < 0 ? clean : clean.slice(0, first)).replace(/\s+/g, ' ').trim()
  if (title) out.title = title.slice(0, 200)
  return out
}

type Recognition = { lang: string; onresult: (e: { results: { 0: { transcript: string } }[] }) => void; onerror: () => void; onend: () => void; start: () => void }
const Recogniser = (): (new () => Recognition) | undefined => (window as any).SpeechRecognition ?? (window as any).webkitSpeechRecognition

export const canListen = () => !!Recogniser()

/** One sentence from the microphone. The browser may send the audio to its maker to turn it into text. */
export function listen(): Promise<string> {
  return new Promise((resolve, reject) => {
    const r = new (Recogniser()!)()
    let heard = ''
    r.lang = 'en-IN'
    r.onresult = (e) => { heard = e.results[0][0].transcript }
    r.onerror = () => reject(new Error('Could not hear that. Check the microphone permission, or type instead.'))
    r.onend = () => (heard ? resolve(heard) : reject(new Error('Nothing was heard.')))
    r.start()
  })
}
