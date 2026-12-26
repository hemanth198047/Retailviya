# Known limitations
- No AI yet: no background removal, OCR, recognition or generated descriptions.
- Interface is English only.
- The camera, live barcode scanner and audio have not been tried on a physical phone. Browser tests used file upload.
- WebP and HEIC photographs are refused (set iPhones to "Most Compatible").
- No duplicate detection beyond barcode and identical photo; no variants; no supplier import; no reservations or orders.
- One store per business; roles are fixed.
- Offline capture needs one online visit first. A queued capture lives in that browser; clearing site data loses it.
- Product lists refresh by page reload of the screen; no live updates.
- Performance at 15,000 or 100,000 products has not been measured.
- Containers and PowerShell start and stop are checked by CI on
  Linux, not on Windows itself. PowerShell backup and restore have never been run.

## Local AI
- Image enhancement is not built.
- The vision model has only been exercised against a test stand-in.
- Not tried on an NVIDIA card or a Windows desktop.
- No job priorities beyond photographs first. No automatic start after reboot.
- The worker token is stored as plain text on the worker computer.

## Phases 3 to 7
- No online payment. A provider, a merchant account and credentials are needed.
- Phone numbers on public orders and enquiries are not verified. Anyone can enter someone else's number. A web order
  records offer consent only for a number not seen before, and labels it unverified.
- The order rate limit is per address, in memory, on one server.
- Customer data can be viewed and consent withdrawn, but there is no delete or export of one customer's data yet.
- There is no privacy notice page. Add one before opening the shop to the public.
- Orders do not reserve stock. It is deducted on confirmation, which fails if stock has run out.
- PDF import guesses columns from their positions; scanned PDFs are not read.
- Picture uploads are limited to 15 MB at a time.
- Video records in real time and the format (MP4 or WebM) depends on the browser. Voice recording needs HTTPS and was not tried with a microphone.
- Printing to PDF, QR scanning and WhatsApp links were not tried on real devices.
