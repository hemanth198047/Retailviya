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
