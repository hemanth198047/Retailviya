# Implementation tracker
Statuses: Not started, In progress, Implemented, Tested, Verified, Blocked, Deferred.
"Tested" means automated or scripted checks passed. Nothing is "Verified" until the pilot uses it on real devices.

| ID | Studio | Feature (spec §) | Phase | Priority | Status | Evidence / gaps |
|---|---|---|---|---|---|---|
| RV-001 | Platform | Multi-tenancy (11) | 0 | P0 | Tested | FoundationTest isolation |
| RV-002 | Platform | Sign-in, roles, team (13) | 0 | P0 | Tested | No reset, MFA, scopes |
| RV-003 | Platform | Onboarding (119) | 0 | P1 | In progress | Registration and settings only |
| RV-004 | Platform | Environments, scripts, backup (145, 146) | 0 | P0 | In progress | dev, test run locally; containers pass CI; not run on Windows |
| RV-010 | Catalog | Product master (20) | 1 | P0 | In progress | Core fields; no variants, per-field provenance |
| RV-011 | Catalog | Express capture, offline queue (22) | 1 | P0 | Tested | No voice, no languages |
| RV-012 | Catalog | Barcode scan, lookup, labels (23) | 1 | P0 | In progress | Camera scan untested on device |
| RV-013 | Catalog | Verification workflow, bulk review (31, 32) | 1 | P0 | Tested | Subset of states; no inline editing |
| RV-014 | Catalog | Publishing to web catalogue (33) | 1 | P0 | Tested | No scheduling |
| RV-015 | Photography | Capture and storage (34) | 1 | P0 | In progress | No guidance or templates |
| RV-016 | Inventory | Stock ledger, counts (44) | 1 | P0 | Tested | No reservations, transfers |
| RV-017 | Workforce | Assignments, per-person counts (97, 98) | 1 | P1 | Implemented | Targets not tracked automatically |
| RV-018 | Command centre | Overview (21, 112) | 1 | P1 | In progress | Counts only |
| RV-019 | Marketplace | Abhixo contract (87) | 1 | P1 | Blocked | Needs Abhixo repository |
| RV-020 | WhatsApp | Manual share and enquiry links (51) | 4 | P2 | Implemented | Links only |
| RV-100 | AI | Local worker, image and text processing (19, 24-27, 35, 36) | 2 | P1 | Partly done | Server tests, worker tests, browser run with a stand-in vision model. Missing: image enhancement, real vision model, GPU and Windows trial |
| RV-200 | Supplier | Imports, rights, duplicates, variants (29, 30, 40-43) | 3 | P1 | Partly done | Server tests and browser run. Missing: supplier contracts and purchase records, fuzzy duplicates, ZIP over 15 MB, real supplier files |
| RV-300 | Catalogue | PDF catalogues, QR (50, 64-67, 71) | 4 | P1 | Partly done | Server tests and browser run. PDF is made with the browser print function. No official WhatsApp API |
| RV-400 | Design, Brand, Social, Campaign | (55-58, 73-80, 109-111) | 5 | P2 | Partly done | Fixed layouts, not a free-form editor. No automatic posting. No generated marketing text |
| RV-500 | Video | (59-63) | 6 | P2 | Partly done | Browser slideshow with recorded or uploaded audio. No synthetic voice; records in real time |
| RV-600 | Storefront, Customer | (68-70, 89-93) | 7 | P2 | Partly done | Orders, enquiries, segments, points. Online payment blocked: no provider chosen. No storefront builder |
| RV-700 | Social, Marketplace | Official integrations (74, 75, 85-88) | 8 | P2 | Partly done | Google and Meta product files, marketplace order import: server test and browser run. Files not yet accepted by either platform. All live connections blocked on approvals and credentials |
| RV-800 | Advertising, Intelligence, Analytics | (81-84, 94-96, 101-105) | 9 | P3 | Partly done | Sales and stock insights, simple forecast (not tested with real history), rule-based advice, ad plans with approval. No ad platform, no AI advisor |
| RV-900 | Automation, SaaS | (106-108, 115-121) | 10 | P3 | Partly done | Task rules, plan limits, usage, suspension, help, shop languages (translations unchecked). Billing blocked: no prices or provider. No web admin |
| RV-950 | Advanced | (26, 39, 43) | 11 | P3 | Partly done | Voice entry (not tried with a microphone), multi-item cropping by hand, video frames, similar-photo search, finish-first list, supplier upload link. No automatic object detection; no better forecasting |
| RV-960 | Platform | Production hardening (159) | 12 | P0 | Partly done | PRODUCTION_READINESS.md. Pilot and independent security review not done |

**Next recommended task:** the pilot in PRODUCTION_READINESS.md: real products, supplier files and a phone. Before the
public shop is on: HTTPS on a real domain, a written privacy notice, and a choice about payments.
