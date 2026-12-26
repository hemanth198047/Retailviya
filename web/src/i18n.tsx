import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'

/**
 * Words on the public shop pages, keyed by the English text. The Hindi and Kannada entries were written by a
 * machine and need checking by a fluent speaker before they are switched on (APP_PUBLIC_LANGUAGES).
 */
export const words: Record<string, [hi: string, kn: string]> = {
  'Search products': ['उत्पाद खोजें', 'ಉತ್ಪನ್ನಗಳನ್ನು ಹುಡುಕಿ'],
  'All products': ['सभी उत्पाद', 'ಎಲ್ಲಾ ಉತ್ಪನ್ನಗಳು'],
  'Share on WhatsApp': ['WhatsApp पर भेजें', 'WhatsApp ನಲ್ಲಿ ಹಂಚಿಕೊಳ್ಳಿ'],
  'Print or save as PDF': ['प्रिंट करें या PDF सहेजें', 'ಮುದ್ರಿಸಿ ಅಥವಾ PDF ಉಳಿಸಿ'],
  'Cart': ['कार्ट', 'ಕಾರ್ಟ್'],
  'No products to show yet.': ['अभी कोई उत्पाद नहीं है।', 'ಇನ್ನೂ ಯಾವುದೇ ಉತ್ಪನ್ನಗಳಿಲ್ಲ.'],
  'Product': ['उत्पाद', 'ಉತ್ಪನ್ನ'],
  'Code': ['कोड', 'ಕೋಡ್'],
  'Price': ['कीमत', 'ಬೆಲೆ'],
  'Out of stock': ['स्टॉक में नहीं', 'ಸ್ಟಾಕ್ ಇಲ್ಲ'],
  'Add to cart': ['कार्ट में डालें', 'ಕಾರ್ಟ್‌ಗೆ ಸೇರಿಸಿ'],
  'Ask on WhatsApp': ['WhatsApp पर पूछें', 'WhatsApp ನಲ್ಲಿ ಕೇಳಿ'],
  'Previous': ['पिछला', 'ಹಿಂದಿನ'],
  'Next': ['अगला', 'ಮುಂದಿನ'],
  'Your order': ['आपका ऑर्डर', 'ನಿಮ್ಮ ಆರ್ಡರ್'],
  'Deliver to me': ['घर पर पहुँचाएँ', 'ಮನೆಗೆ ತಲುಪಿಸಿ'],
  'Your name': ['आपका नाम', 'ನಿಮ್ಮ ಹೆಸರು'],
  'Phone': ['फ़ोन', 'ಫೋನ್'],
  'Address': ['पता', 'ವಿಳಾಸ'],
  'Send me offers on WhatsApp (optional)': ['मुझे WhatsApp पर ऑफ़र भेजें (वैकल्पिक)', 'ನನಗೆ WhatsApp ನಲ್ಲಿ ಕೊಡುಗೆಗಳನ್ನು ಕಳುಹಿಸಿ (ಐಚ್ಛಿಕ)'],
  'Total': ['कुल', 'ಒಟ್ಟು'],
  'No payment is taken online. Your name and phone go to the shop to handle this order.': ['ऑनलाइन कोई भुगतान नहीं लिया जाता। ऑर्डर पूरा करने के लिए आपका नाम और फ़ोन दुकान को भेजा जाता है।', 'ಆನ್‌ಲೈನ್‌ನಲ್ಲಿ ಹಣ ಪಡೆಯುವುದಿಲ್ಲ. ಆರ್ಡರ್‌ಗಾಗಿ ನಿಮ್ಮ ಹೆಸರು ಮತ್ತು ಫೋನ್ ಅಂಗಡಿಗೆ ಕಳುಹಿಸಲಾಗುತ್ತದೆ.'],
  'Place order': ['ऑर्डर दें', 'ಆರ್ಡರ್ ಮಾಡಿ'],
  'Order sent. The shop will contact you.': ['ऑर्डर भेज दिया गया। दुकान आपसे संपर्क करेगी।', 'ಆರ್ಡರ್ ಕಳುಹಿಸಲಾಗಿದೆ. ಅಂಗಡಿಯವರು ನಿಮ್ಮನ್ನು ಸಂಪರ್ಕಿಸುತ್ತಾರೆ.'],
  'Ask about this product': ['इस उत्पाद के बारे में पूछें', 'ಈ ಉತ್ಪನ್ನದ ಬಗ್ಗೆ ಕೇಳಿ'],
  'Question': ['सवाल', 'ಪ್ರಶ್ನೆ'],
  'Send question': ['सवाल भेजें', 'ಪ್ರಶ್ನೆ ಕಳುಹಿಸಿ'],
  'Sent. The shop will contact you.': ['भेज दिया गया। दुकान आपसे संपर्क करेगी।', 'ಕಳುಹಿಸಲಾಗಿದೆ. ಅಂಗಡಿಯವರು ನಿಮ್ಮನ್ನು ಸಂಪರ್ಕಿಸುತ್ತಾರೆ.'],
}

const names: Record<string, string> = { en: 'English', hi: 'हिन्दी', kn: 'ಕನ್ನಡ' }
const Lang = createContext('en')

export function useT() {
  const lang = useContext(Lang)
  return (text: string) => (lang === 'en' ? text : words[text]?.[lang === 'hi' ? 0 : 1] ?? text)
}

/** Offers the languages this installation has switched on. */
export function Languages({ offered, children }: { offered: string[]; children: ReactNode }) {
  const [chosen, setChosen] = useState(() => { try { return localStorage.getItem('lang') ?? 'en' } catch { return 'en' } })
  const available = offered.filter((l) => names[l])
  const lang = available.includes(chosen) ? chosen : 'en'
  useEffect(() => { document.documentElement.lang = lang }, [lang])
  return (
    <Lang.Provider value={lang}>
      {available.length > 1 && (
        <p className="toolbar noprint">
          <select aria-label="Language" value={lang} onChange={(e) => { setChosen(e.target.value); try { localStorage.setItem('lang', e.target.value) } catch { /* private mode */ } }}>
            {available.map((l) => <option key={l} value={l}>{names[l]}</option>)}
          </select>
        </p>
      )}
      {children}
    </Lang.Provider>
  )
}
