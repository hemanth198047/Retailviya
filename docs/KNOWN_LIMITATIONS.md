# Known limitations
- The staff interface is English only. Roles are fixed. No reservations or stock transfers.
- Performance with 100,000 products or many users at once has not been measured.
- The camera, live barcode scanner and audio have not been tried on a physical phone. Browser tests used file upload.
- WebP and HEIC photographs are refused (set iPhones to "Most Compatible").
- Offline capture needs one online visit first. A queued capture lives in that browser; clearing site data loses it.
- Product lists refresh by page reload of the screen; no live updates.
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
- Orders do not reserve stock. It is deducted on confirmation, which fails if stock has run out.
- PDF import guesses columns from their positions; scanned PDFs are not read.
- Picture uploads are limited to 15 MB at a time.
- Video records in real time and the format (MP4 or WebM) depends on the browser. Voice recording needs HTTPS and was not tried with a microphone.
- Printing to PDF, QR scanning and WhatsApp links were not tried on real devices.

## Phases 8 to 12
- Channel files follow the published field lists but have not been uploaded to Google or Meta.
- Marketplace orders are typed or pasted; there is no connection to any marketplace.
- Sales figures leave out counter sales. No profit figures.
- Erasing a customer keeps consent history, points entries and order amounts; text typed into reasons is not scrubbed. Backups taken earlier still hold the details.
- Hindi and Kannada wording was written by a machine and is off until checked. Messages from the server stay English.
- Similar-photo search finds near-identical pictures only.
- Supplier files are stored in the database (at most 10 waiting per supplier, 15 MB each) and are not scanned for malware.
- Voice entry depends on the browser, which may send audio to its maker.
- Plan limits are not charged for. See PRODUCTION_READINESS.md for security gaps.
