/** Canvas drawing shared by posters and video. Product photographs are scaled, never recoloured. */
export type Brand = { primary_color: string; accent_color: string; tagline: string; logo?: string | null }
export type Slide = { image?: CanvasImageSource & { width: number; height: number }; headline: string; price: string; caption: string }
export type Theme = { background: string; ink: string; band: string; bandInk: string; accent: string }

export const FORMATS = {
  square: { label: 'Square post 1:1', w: 1080, h: 1080 },
  portrait: { label: 'Portrait post 4:5', w: 1080, h: 1350 },
  story: { label: 'Story or reel 9:16', w: 1080, h: 1920 },
  wide: { label: 'Wide 16:9', w: 1920, h: 1080 },
  a4: { label: 'A4 poster', w: 1240, h: 1754 },
}
export type Format = keyof typeof FORMATS

export function themes(brand: Brand): Record<string, { label: string; greeting: string; theme: Theme }> {
  const t = (background: string, ink: string, band: string, bandInk: string, accent: string) => ({ background, ink, band, bandInk, accent })
  return {
    brand: { label: 'Brand colours', greeting: '', theme: t('#ffffff', '#17211f', brand.primary_color, '#ffffff', brand.accent_color) },
    diwali: { label: 'Diwali', greeting: 'Happy Diwali', theme: t('#2a0f3d', '#fff4d6', '#7a1f3d', '#fff4d6', '#ffb627') },
    ugadi: { label: 'Ugadi', greeting: 'Happy Ugadi', theme: t('#fdf6e3', '#1f3d1f', '#2e6b30', '#ffffff', '#c97b00') },
    ganesha: { label: 'Ganesh Chaturthi', greeting: 'Happy Ganesh Chaturthi', theme: t('#fff3e6', '#4a1c0b', '#b3450e', '#ffffff', '#e2a100') },
    newyear: { label: 'New Year', greeting: 'Happy New Year', theme: t('#0c1c33', '#ffffff', '#1d4e89', '#ffffff', '#ffd166') },
  }
}

export function loadImage(src: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const image = new Image()
    image.onload = () => resolve(image)
    image.onerror = () => reject(new Error('A photograph could not be loaded.'))
    image.src = src
  })
}

export function wrap(ctx: CanvasRenderingContext2D, text: string, width: number, maxLines: number): string[] {
  const lines: string[] = []
  let line = ''
  for (const word of text.split(/\s+/).filter(Boolean)) {
    const next = line ? `${line} ${word}` : word
    if (line && ctx.measureText(next).width > width) {
      lines.push(line)
      line = word
    } else line = next
  }
  if (line) lines.push(line)
  if (lines.length > maxLines) return [...lines.slice(0, maxLines - 1), `${lines[maxLines - 1]}…`]
  return lines
}

export function drawSlide(ctx: CanvasRenderingContext2D, w: number, h: number, theme: Theme, slide: Slide, footer: string,
  logo?: HTMLImageElement, zoom = 1) {
  const unit = Math.min(w, h) / 100
  const font = (size: number, weight = 700) => `${weight} ${size * unit}px system-ui, "Noto Sans", sans-serif`
  ctx.fillStyle = theme.background
  ctx.fillRect(0, 0, w, h)
  ctx.textAlign = 'center'
  ctx.textBaseline = 'top'

  let y = 4 * unit
  if (logo) {
    const height = 9 * unit
    const width = Math.min(logo.width * (height / logo.height), w * 0.5)
    ctx.drawImage(logo, (w - width) / 2, y, width, height)
    y += height + 2 * unit
  }
  ctx.fillStyle = theme.ink
  ctx.font = font(6.5)
  for (const line of wrap(ctx, slide.headline, w - 10 * unit, 2)) {
    ctx.fillText(line, w / 2, y)
    y += 8 * unit
  }

  const bandHeight = 24 * unit
  const room = h - bandHeight - y - 4 * unit
  if (slide.image && room > 0) {
    const scale = Math.min((w - 8 * unit) / slide.image.width, room / slide.image.height)
    const iw = slide.image.width * scale * zoom
    const ih = slide.image.height * scale * zoom
    ctx.save()
    ctx.beginPath()
    ctx.rect(0, y + 2 * unit, w, room)
    ctx.clip()
    ctx.drawImage(slide.image, (w - iw) / 2, y + 2 * unit + (room - ih) / 2, iw, ih)
    ctx.restore()
  }

  const top = h - bandHeight
  ctx.fillStyle = theme.band
  ctx.fillRect(0, top, w, bandHeight)
  ctx.fillStyle = theme.accent
  ctx.fillRect(0, top, w, unit)
  ctx.fillStyle = theme.bandInk
  ctx.font = font(4, 500)
  let row = top + 3 * unit
  for (const line of wrap(ctx, slide.caption, w - 10 * unit, 2)) {
    ctx.fillText(line, w / 2, row)
    row += 5 * unit
  }
  if (slide.price) {
    ctx.fillStyle = theme.accent
    ctx.font = font(7)
    ctx.fillText(slide.price, w / 2, top + 13 * unit)
  }
  ctx.fillStyle = theme.bandInk
  ctx.font = font(2.6, 400)
  ctx.fillText(footer, w / 2, h - 3.5 * unit)
}
