# Feature status by layer
T = built and tested, B = built, – = not built. Documentation exists for every row listed.

| ID | UI | Backend | Database | Security | Tests | Integration |
|---|---|---|---|---|---|---|
| RV-001 | n/a | T | T | T | T | n/a |
| RV-002 | B | T | T | T | T | – (email) |
| RV-011 | T | T | T | T | T | n/a |
| RV-012 | B | T | T | T | T | n/a |
| RV-013 | T | T | T | T | T | n/a |
| RV-014 | T | T | T | T | T | – (Abhixo) |
| RV-016 | B | T | T | T | T | n/a |
| RV-017 | B | B | B | B | – | n/a |
| RV-020 | B | n/a | n/a | n/a | – | not verified with WhatsApp |

Features not listed are not built.

## Phase 2, local AI (2026-12-26)
Working with tests: worker pairing, job queue, background copy, photo checks, MRP reading, review and accept.
Name and description suggestions: tested with a stand-in model only. Image enhancement: not built.

## Phases 3 to 7 (2026-12-26)
| Phase | Working, with server tests and a browser run | Not built |
|---|---|---|
| 3 Supplier imports | CSV, Excel, text PDF, picture ZIP, mapping, permission, exact duplicates, variants, stores, bulk change, reconciliation | Fuzzy duplicates, purchase records |
| 4 Catalogues | Product and catalogue links, QR, printable layouts, enquiry link, consent record | Official WhatsApp API and integration framework |
| 5 Design | Brand kit, poster templates, festival themes, calendar, starter captions | Free-form editor, image templates for listings, automatic posting |
| 6 Video | Storyboard, captions, voice recording or audio file, export, four sizes | Synthetic voice, server rendering |
| 7 Shop | Product pages, cart, orders with pay on pickup or delivery, enquiries, segments, points | Online payment, storefront builder, customer accounts |

## Phases 8 to 12 (2026-12-26)
| Phase | Working, with server tests and a browser run | Not built or blocked |
|---|---|---|
| 8 Channels | Product files, validation, order import | Live connections (blocked) |
| 9 Intelligence | Insights, rule advice, ad plans | Ad platforms, AI advisor |
| 10 Automation and SaaS | Task rules, limits, help, languages | Billing (blocked), web admin |
| 11 Productivity | Photo tools, supplier link; voice has a parser test only | Automatic object detection |
| 12 Hardening | Privacy tools, isolation, speed, backup, accessibility checks | Pilot, independent review, monitoring |
