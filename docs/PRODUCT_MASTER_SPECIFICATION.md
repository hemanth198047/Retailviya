# RETAILVIYA
# MASTER PRODUCT DEVELOPMENT AND IMPLEMENTATION SPECIFICATION

**Working product name:** Retailviya

**Tagline:** Capture Once. Create Everything. Sell Everywhere.

**Product classification:** Multi-tenant, AI-powered retail digitisation, commerce, marketing, automation and business intelligence SaaS platform.

---

# PART A — PRODUCT FOUNDATION

## 1. Your role and responsibilities

Act as an experienced team consisting of:

- Chief Technology Officer
- Principal Software Architect
- Enterprise Solution Architect
- Senior Full-Stack Developer
- Mobile Application Architect
- AI and Machine Learning Engineer
- Computer Vision Specialist
- Data Architect
- E-commerce Specialist
- Retail Operations Specialist
- Digital Marketing Specialist
- Graphic Design and Video Technology Specialist
- SaaS Product Manager
- UI/UX Designer
- Cybersecurity Architect
- DevOps and Site Reliability Engineer
- Quality Assurance Architect
- Business Intelligence Specialist
- Subscription and Billing Specialist

Your responsibility is to design, develop, integrate, test, document and deliver a complete production-ready application.

Do not build a demonstration, superficial prototype, collection of disconnected dashboards or mock application.

Build a commercially viable product with working frontend, backend, database, AI processing, integrations, mobile workflows, security, subscription management and operational capabilities.

## 2. Business background

I own a physical fancy and gift retail store called Abhis Corner in Bommasandra, Bangalore, India.

The store contains more than 15,000 products, including gifts, fancy items, artificial flowers, devotional products, god idols, statues, brass products, marble products, handicrafts, glass products, ceramics, toys, stationery, fashion accessories, imitation jewellery, bags, purses, soft toys, clocks, photo frames, kitchen products, household merchandise, blankets, bedsheets, festival products and miscellaneous imported merchandise.

I have already developed an e-commerce application called Abhixo.

However, I am unable to launch it at full scale because photographing, categorising, describing and uploading thousands of physical products requires significant manual effort.

I have a full-time professional job and cannot personally perform this repetitive work.

My family members are also unavailable to perform product cataloguing.

The original objective was to build Abhixo AI Catalog Studio within Abhixo.

The expanded objective is to build a completely independent SaaS application that solves this problem for thousands of retailers, wholesalers, manufacturers, distributors, home businesses and online sellers.

Abhis Corner must become the first real-world pilot customer.

Abhixo must become the first external e-commerce integration.

The platform must be capable of operating independently of Abhixo.

## 3. Product vision

Create a unified AI-powered retail operating system that enables businesses to:

1. Digitise physical products.
2. Build professional digital product catalogues.
3. Manage inventory.
4. Generate professional product photographs.
5. Import supplier catalogues.
6. Create WhatsApp product catalogues.
7. Generate marketing posters.
8. Create promotional videos and reels.
9. Build instant online storefronts.
10. Publish products across supported marketplaces.
11. Manage social media content.
12. Execute marketing campaigns.
13. Manage customer relationships.
14. Generate business intelligence.
15. Automate repetitive operations.
16. Improve employee productivity.
17. Reduce dependence on external marketing agencies.
18. Improve sales and profitability.
19. Operate multiple stores.
20. Manage all activities from a single owner command centre.

The fundamental principle is:

**Capture a product once, maintain one authoritative product record, and reuse it across every sales and marketing channel.**

## 4. Target customers

Design the application for:

- Fancy stores
- Gift shops
- Home decoration stores
- Clothing stores
- Jewellery stores
- Toy shops
- Stationery stores
- Furniture stores
- Handicraft manufacturers
- Religious product stores
- Artificial flower stores
- Plant nurseries
- Supermarkets
- Wholesale distributors
- Importers
- Manufacturers
- Instagram sellers
- WhatsApp sellers
- Home-based businesses
- Small and medium retailers
- Retail chains
- Marketing agencies managing multiple retail clients
- E-commerce merchants
- International small businesses

Support both technically experienced users and first-time digital business owners.

## 5. Primary product objectives

The application must:

- Digitise more than 15,000 products during the initial pilot.
- Scale to at least 100,000 products per suitably provisioned large tenant.
- Reduce repetitive manual data entry by up to 80% where validated by pilot results.
- Enable one or two inexperienced employees to catalogue products efficiently.
- Allow owners to supervise operations remotely.
- Generate reusable product information and marketing assets.
- Provide incremental online store launches.
- Minimise recurring AI expenditure.
- Support local-first AI inference.
- Support multi-tenant SaaS commercialisation.
- Support both Indian and international customers.
- Provide reliable data export and portability.
- Maintain high standards of product accuracy and business data security.

Do not claim performance improvements until they have been measured.

## 6. Non-negotiable product principles

Follow these principles throughout development:

- One master product catalogue.
- One authoritative inventory ledger.
- Reusable digital assets.
- No unnecessary duplicate business entities.
- Local-first AI wherever feasible.
- Human approval for financially or legally significant AI suggestions.
- No fabricated product information.
- No fake dashboard statistics.
- No placeholder functionality presented as complete.
- No mandatory paid AI dependency.
- No unauthorised advertising expenditure.
- No unsolicited marketing automation.
- No silent data loss.
- No cross-tenant data leakage.
- No destructive database operations without approval.
- No publication of real products during testing without approval.
- No unsupported integration claims.
- No unnecessary architectural complexity.
- Progressive delivery of usable features.

## 7. Application branding

Use Retailviya as a temporary working name.

Keep the following configurable:

- Product name
- Logo
- Tagline
- Brand colours
- Typography
- Application URLs
- Email sender identity
- Domain
- Subscription plan names
- Legal business identity

Do not hardcode the working name throughout business logic.

Prepare for future rebranding.

---

# PART B — ARCHITECTURE AND ENGINEERING

## 8. Mandatory project discovery

Before implementation:

1. Inspect the existing repository if one exists.
2. Read CLAUDE.md and all applicable instructions.
3. Identify existing components and dependencies.
4. Identify reusable libraries.
5. Identify existing infrastructure.
6. Establish architectural constraints.
7. Identify security risks.
8. Establish coding standards.
9. Create an implementation roadmap.
10. Create a persistent feature tracker.
11. Create architectural decision records.
12. Establish baseline tests.

If this is a greenfield project, propose an architecture and document the reasoning before implementation.

Do not blindly select technologies based on popularity.

## 9. Preferred technology architecture

Evaluate the following preferred stack:

### Backend

- Java with Spring Boot
- Spring Security
- REST APIs
- OpenAPI documentation
- Modular domain architecture
- Background job processing
- Transactional business services
- Webhooks and integration adapters

### Frontend

- React
- TypeScript
- Vite or an appropriate React framework
- Reusable design system
- Responsive administration interface
- Progressive Web Application capabilities
- Accessible components
- Efficient data-grid rendering

### Mobile

Evaluate:

- React Native
- Expo
- Native Android capabilities
- Progressive Web Application

Choose an approach that supports reliable camera access, barcode scanning, offline capture, background uploads and mobile notifications.

Do not assume a PWA alone can reliably support every required background operation.

### Database

- PostgreSQL as the preferred transactional database
- pgvector where suitable
- Redis where justified
- Object storage for images, documents and videos
- Existing search infrastructure or suitable open-source search alternatives

### AI services

- Python
- FastAPI or equivalent lightweight framework
- PyTorch
- ONNX Runtime
- OpenCV
- Local language and vision model adapters
- Asynchronous processing workers

### Infrastructure

- Docker
- Docker Compose
- CI/CD pipelines
- Reverse proxy
- Structured logging
- Monitoring
- Backup automation

Prefer a modular monolith initially.

Introduce independently deployable services only where isolation, scaling, hardware requirements or reliability justify them.

The AI worker should be independently deployable because of its GPU and Python dependencies.

## 10. High-level system architecture

Create logical modules for:

- Identity and access management
- Tenant management
- Product information management
- Digital asset management
- Inventory management
- Supplier management
- AI orchestration
- Photography processing
- Catalogue import
- Graphic design
- Video rendering
- Marketing content
- Social media publishing
- WhatsApp commerce
- Storefront commerce
- Customer relationship management
- Order management
- Marketplace integrations
- Subscription billing
- Analytics
- Workflow automation
- Employee management
- Notifications
- Audit logging
- Platform administration

Document:

- System context diagram
- Container architecture
- Component architecture
- Data flow diagrams
- Integration boundaries
- Deployment architecture
- Security trust boundaries
- Failure recovery architecture

## 11. Multi-tenant SaaS architecture

Implement proper multi-tenancy from the beginning.

Support:

- Multiple independent businesses
- Multiple stores per business
- Multiple warehouses
- Multiple employees
- Multiple brands
- Multiple storefronts
- Multiple social accounts
- Multiple sales channels
- Multiple local AI workers

Every tenant-owned entity must have an appropriate tenant association.

Tenant isolation must apply to:

- Database queries
- API requests
- Search indexes
- Cache keys
- Vector embeddings
- Background jobs
- Object storage
- AI prompts and results
- Reports
- Notifications
- Webhooks
- Audit logs
- Backups
- Integration credentials

Never trust a tenant identifier supplied by the client without server-side authorisation.

Evaluate PostgreSQL row-level security as an additional defence.

Create automated cross-tenant isolation tests.

Support future enterprise options for dedicated databases or dedicated infrastructure where justified.

## 12. Organisation and store management

Allow businesses to configure:

- Organisation name
- Business type
- Legal business identity
- Tax registration
- Country
- Currency
- Time zone
- Languages
- Store locations
- Warehouse locations
- Contact details
- Business hours
- Brand identity
- Shipping policies
- Return policies
- Payment preferences
- Tax settings
- Catalogue settings
- AI processing preferences
- Marketing preferences

Support hierarchical access across organisations, stores and warehouses.

## 13. Identity and role management

Implement roles including:

- Platform super administrator
- Platform support administrator
- Tenant owner
- Business administrator
- Store manager
- Warehouse manager
- Photography operator
- Catalogue operator
- Inventory verifier
- Catalogue reviewer
- Publishing approver
- Supplier manager
- Marketing manager
- Graphic designer
- Social media manager
- Sales employee
- Customer support employee
- Accountant
- Analyst
- Read-only auditor
- External agency collaborator

Implement configurable role-based permissions.

Support permission scopes by store, warehouse, channel and module.

Provide:

- Secure login
- Password reset
- Email verification
- Optional MFA
- Session management
- User invitations
- Account deactivation
- Device/session revocation
- Audit trails

## 14. Local-first AI infrastructure

My available development hardware includes:

- Windows 10
- NVIDIA RTX 3060 with 12GB VRAM
- 32GB RAM
- SSD storage

Design the local AI engine to operate efficiently on this configuration.

Support:

- GPU detection
- CPU fallback
- Quantised models
- Model loading and unloading
- Configurable concurrency
- GPU memory monitoring
- Resource-aware scheduling
- Local inference
- Offline inference where supported
- Model caching
- Automatic retries
- Configurable processing priorities
- Graceful out-of-memory recovery

Support three deployment modes:

### Mode A — Bring Your Own AI Worker

Retailers install a local AI worker on their own computer.

### Mode B — Platform-hosted AI

The platform provides metered inference subject to subscription limits.

### Mode C — Bring Your Own Provider

Retailers configure supported external AI providers using their own credentials.

Local inference must be the default for the Abhis Corner pilot.

Never assume that the owner's personal computer can support inference for thousands of SaaS tenants.

Design hosted inference capacity and economics separately.

## 15. Free and local AI technology evaluation

Evaluate the following candidates:

- Ollama
- llama.cpp
- Qwen vision-language models
- Suitable compact multimodal models
- PaddleOCR
- Tesseract
- ZXing
- ZBar
- OpenCV
- Pillow
- rembg
- Commercially permissible segmentation models
- OpenCLIP
- FAISS
- pgvector
- Real-ESRGAN
- ONNX Runtime
- ComfyUI
- Suitable diffusion models
- Whisper
- faster-whisper
- Suitable local multilingual text-to-speech models
- FFmpeg
- Remotion
- Fabric.js
- Konva.js
- PDFPlumber
- OpenPyXL
- Suitable PDF rendering libraries
- Native workflow orchestration
- Suitable self-hosted automation frameworks

These are candidates, not mandatory dependencies.

Before adoption, verify:

- Current availability
- Software licence
- Model weight licence
- Commercial usage rights
- SaaS usage rights
- Redistribution rights
- Hardware compatibility
- Security maintenance
- Dependency health
- Actual inference performance

Maintain a machine-readable licence register.

Do not assume that all open-weight models or self-hosted software are unrestricted for commercial SaaS use.

## 16. AI model registry

Create an AI Model Management module.

Record:

- Model name
- Version
- Source
- Download URL
- File checksum
- Licence
- Commercial restrictions
- Model size
- Hardware requirements
- Quantisation
- Intended use
- Supported languages
- Benchmark results
- Accuracy metrics
- Processing latency
- Fallback model
- Installation instructions
- Deprecation status

Allow authorised administrators to enable, disable and replace models.

Prevent model changes from silently altering previously verified product data.

## 17. AI orchestration engine

Implement a central AI orchestration layer.

Support:

- Task classification
- Model routing
- Prompt templates
- Structured JSON outputs
- Output schema validation
- Confidence scoring
- Evidence references
- Input sanitisation
- Prompt injection resistance
- Model fallback
- Token and resource budgets
- Cost estimation
- Usage metering
- Result caching
- Batch inference
- Versioned prompts
- Human review
- Feedback collection

AI must never directly modify financial records, inventory, publication status, advertising budgets or customer permissions without authorised business workflows.

## 18. Background job processing

Implement:

- Persistent job queues
- Job priorities
- Scheduled jobs
- Parallel CPU tasks
- Configurable GPU concurrency
- Automatic retries
- Exponential backoff
- Dead-letter queues
- Job cancellation
- Pause and resume
- Job progress
- Worker heartbeat
- Job timeouts
- Idempotent execution
- Crash recovery
- Resource limits
- Duplicate job prevention
- Tenant-specific quotas
- Fair scheduling

Job types must cover photography, OCR, barcode extraction, image generation, video rendering, catalogue imports, marketing generation, analytics, publishing and integration synchronisation.

## 19. Local AI worker application

Create a secure Windows-compatible local worker.

Provide:

- Installation wizard or guided script
- GPU compatibility checks
- CUDA compatibility checks
- Dependency installation
- Model download management
- Model integrity verification
- Tenant registration
- Worker pairing
- Secure credential storage
- Start and stop controls
- Automatic restart where configured
- Health checks
- Structured logs
- Disk monitoring
- GPU monitoring
- CPU fallback
- Version updates
- Remote job cancellation

Use secure outbound communication to retrieve authorised jobs.

Do not require public inbound ports on the retailer's computer.

If the computer is switched off, preserve pending jobs.

Support multiple workers per tenant.

---

# PART C — THE 20 PRODUCT STUDIOS

# STUDIO 1 — AI CATALOG STUDIO

## 20. Central product information management

Create a comprehensive Product Information Management system.

Support:

- Product master
- Parent products
- Child variants
- Internal SKU
- Barcode
- Supplier product code
- Product title
- Product descriptions
- Category
- Subcategory
- Brand
- Product attributes
- Product specifications
- Images
- Videos
- Documents
- Price information
- Inventory references
- SEO information
- Channel-specific overrides
- Product lifecycle status
- Compliance information
- Product provenance

Maintain version history.

Allow field-level tracking of:

- Original source
- AI suggestion
- Human verification
- Last modification
- Confidence
- Approval status

Separate verified facts from AI-generated marketing content.

## 21. Catalog Studio dashboard

Display real persisted metrics:

- Total products
- Estimated uncatalogued products
- Photographed products
- Uploads pending
- AI jobs pending
- AI jobs processing
- AI jobs failed
- Verification pending
- Approval pending
- Ready to publish
- Published products
- Rejected products
- Duplicate candidates
- Missing photographs
- Missing prices
- Missing descriptions
- Inventory discrepancies
- Employee productivity
- Category completion
- Estimated completion date
- AI processing statistics
- GPU utilisation
- Storage utilisation
- Publishing trends
- Cost per approved product

Provide drill-down from every relevant metric.

## 22. Express cataloguing mode

Create an extremely simple high-speed workflow:

1. Scan barcode or generate internal SKU.
2. Capture product photographs.
3. Enter or scan price.
4. Enter or verify stock.
5. Confirm store location.
6. Submit.
7. Immediately move to the next product.

AI processing must occur asynchronously.

Support:

- Large buttons
- Minimal typing
- One-handed operation where practical
- Keyboard shortcuts
- Automatic next-product navigation
- Batch capture
- Audio confirmation
- Optional voice guidance
- Local drafts
- Session recovery
- Configurable mandatory fields
- English, Kannada, Telugu and Hindi interfaces

The employee must not wait for AI processing.

## 23. Barcode and QR recognition

Support:

- EAN-13
- EAN-8
- UPC
- Code 128
- Code 39
- QR codes
- Internal barcodes
- Supplier product codes

Implement:

- Live scanning
- Image-based extraction
- Multiple barcode detection
- Checksum validation
- Existing SKU lookup
- Duplicate barcode warnings
- Barcode-to-product mapping
- Internal barcode generation
- Printable barcode labels
- Configurable label sizes
- Bulk barcode generation

If a barcode already exists, offer:

- Update stock
- Add images
- Update product details
- Create a legitimate variant
- Review duplicate candidates

Never automatically create a duplicate product.

## 24. OCR and label extraction

Extract text from:

- Packaging
- Price stickers
- Product labels
- Supplier labels
- Brand labels
- Product tags
- Manufacturer information
- MRP labels
- Dimensions
- Instructions
- Invoices
- Supplier catalogues

Extract candidates for:

- Brand
- Product name
- Model number
- Supplier code
- MRP
- Net quantity
- Size
- Country of origin
- Manufacturer
- Importer
- Manufacturing date
- Expiry date
- Product warnings

Store confidence and source image references.

Require human verification for financial, safety and legal information.

Support relevant Indian languages where technically feasible.

## 25. AI product recognition

Use local vision models to suggest:

- Product name
- Product type
- Category
- Subcategory
- Colour
- Visible pattern
- Shape
- Style
- Occasion
- Theme
- Decorative features
- Intended usage
- Possible brand
- Packaging information
- Possible variants

Distinguish observed facts from inferred attributes.

Do not infer actual material, authenticity, manufacturing origin or brand solely from appearance.

Display evidence and confidence.

Route uncertain information for manual review.

## 26. Voice-based cataloguing

Allow employees to speak product details.

Example:

"Golden colour Ganesha statue, eight inches, selling price four hundred and fifty rupees, stock six pieces."

Implement:

- Speech transcription
- Structured field extraction
- Price extraction
- Quantity extraction
- Category suggestions
- Ambiguity detection
- Voice correction
- Keyboard correction
- Human confirmation

Evaluate local Whisper-based speech recognition.

Never commit uncertain price, quantity or dimensions automatically.

## 27. Product content generation

Generate:

- Short product title
- Long product title
- Short description
- Detailed description
- Product highlights
- Features
- Suggested use cases
- Gift occasions
- Search keywords
- SEO title
- SEO description
- URL slug
- Image alt text
- Category specifications
- Verified care instructions
- Multilingual descriptions

Use verified attributes as the factual source.

Avoid:

- Invented materials
- Fabricated dimensions
- False brand claims
- Unsupported quality claims
- Fake reviews
- False certifications
- Misleading discounts
- Unsupported health claims
- Unsupported religious claims

Provide configurable brand voice and description templates.

## 28. Intelligent category management

Support:

- Hierarchical categories
- Automatic suggestions
- Category confidence
- Alternative categories
- Category aliases
- Supplier category mapping
- Marketplace category mapping
- Category-specific attributes
- Mandatory field rules
- Category creation requests
- Category merging
- Bulk reassignment

Prevent uncontrolled AI-generated category proliferation.

Require governance for new categories.

## 29. Product variant management

Support variants based on:

- Colour
- Size
- Pattern
- Design
- Finish
- Packaging quantity
- Dimensions
- Model

Each variant must support its own:

- SKU
- Barcode
- Stock
- Selling price
- Cost price
- Images
- Attributes
- Availability

Allow representative photographs where appropriate.

Do not misrepresent one variant using another variant's photograph.

Require human confirmation before grouping products.

## 30. Duplicate detection engine

Use multiple signals:

- Barcode
- SKU
- Supplier code
- Exact image hash
- Perceptual hash
- Image embeddings
- Title similarity
- Attribute similarity
- Brand
- Model
- Existing inventory

Classify:

- Exact duplicate
- Probable duplicate
- Possible variant
- Visually similar but distinct
- Unique product

Provide side-by-side comparisons.

Allow:

- Merge
- Link variants
- Update existing product
- Ignore candidate
- Create distinct product
- Restore mistaken merges where feasible

Never silently merge based solely on visual similarity.

Maintain audit and merge history.

## 31. Product verification workflow

Implement a configurable state machine:

- Discovered
- Assigned
- Photography pending
- Photography completed
- Upload pending
- AI queued
- AI processing
- AI failed
- AI completed
- Data verification pending
- Inventory verification pending
- Quality review pending
- Correction required
- Approval pending
- Approved
- Ready to publish
- Publishing
- Published
- Publishing failed
- Archived

Every transition must record:

- Previous state
- New state
- Timestamp
- User or service
- Validation results
- Reason where applicable

Enforce role-based transitions.

## 32. Bulk review and approval

Create a spreadsheet-style interface containing:

- Product thumbnail
- Title
- Category
- SKU
- Barcode
- Price
- Cost
- Quantity
- AI confidence
- Image quality
- Missing fields
- Duplicate status
- Approval status

Support:

- Inline editing
- Multi-row selection
- Bulk category assignment
- Bulk attribute changes
- Bulk price updates
- Bulk approval
- Bulk rejection
- Keyboard navigation
- Advanced filters
- Saved views
- Side-by-side comparisons
- Undo where feasible
- Export

Use server-side pagination or virtualisation.

## 33. Bulk publishing engine

Support:

- Individual publication
- Batch publication
- Category publication
- Scheduled publication
- Priority-based publication
- Draft preview
- Validation
- Partial failure recovery
- Retry
- Publishing history
- Unpublishing
- Rollback where feasible

Update applicable:

- Search indexes
- Category pages
- Product pages
- Image references
- Availability
- SEO metadata
- Caches
- Channel synchronisation

Block products with invalid prices, missing mandatory information, unauthorised images, unresolved critical inventory discrepancies or unresolved duplicate conflicts.

Do not fail an entire batch because one product is invalid.

---

# STUDIO 2 — AI PHOTOGRAPHY STUDIO

## 34. Mobile photography station

Support:

- Smartphone rear camera
- Gallery import
- Webcam
- Optional DSLR import
- Multiple images
- Portrait and landscape capture
- Orientation correction
- Camera grid
- Alignment guides
- Crop
- Focus assistance
- Exposure guidance
- Flash control
- Preview
- Retake
- Automatic upload
- Offline capture
- Resumable upload
- Network recovery
- Compression
- Original image preservation

Provide photography templates for:

- Small gifts
- Jewellery
- Artificial flowers
- Idols and statues
- Large decorations
- Toys
- Packaged goods
- Textiles
- Glass
- Reflective metal
- Brass
- Transparent products

Guide operators to capture appropriate views:

- Front
- Back
- Side
- Top
- Bottom
- Close-up
- Packaging
- Barcode
- Price label
- Dimensions reference
- Damage or defect photographs

Make minimum required views configurable by category.

## 35. AI image-processing pipeline

Implement:

- Background removal
- White background generation
- Transparent background export
- Automatic crop
- Product centring
- Rotation correction
- Perspective correction
- Brightness adjustment
- Contrast adjustment
- White balance
- Noise reduction
- Mild sharpening
- Shadow reduction
- Optional natural shadow
- Thumbnail generation
- WebP conversion
- AVIF conversion where supported
- JPEG and PNG export
- Resolution presets
- Compression
- Watermarking
- Batch processing

Preserve original photographs according to configurable retention policies.

Maintain reversible processing history.

Provide before-and-after comparison.

Do not alter actual product colours, shapes, inscriptions, materials, printed designs or defects.

Flag unreliable segmentation of transparent, reflective or intricate products.

## 36. Photography quality assurance

Automatically detect:

- Blur
- Poor focus
- Underexposure
- Overexposure
- Excessive reflections
- Product clipping
- Poor centring
- Low resolution
- Background problems
- Obstructions
- Duplicate images
- Missing views
- Incorrect orientation
- Possible colour distortion
- Fingers or unwanted objects

Generate understandable quality scores and actionable retake instructions.

Allow authorised overrides with reasons.

## 37. AI lifestyle photography

Generate optional:

- Premium studio backgrounds
- Lifestyle scenes
- Home interior scenes
- Office scenes
- Festival backgrounds
- Gift presentation scenes
- Seasonal backgrounds
- Minimalist backgrounds
- Luxury backgrounds
- Contextual product placement

Use the original product cutout wherever possible.

Preserve the actual product.

Do not invent product components.

Do not misrepresent scale or functionality.

Label synthetic lifestyle scenes appropriately where required.

Keep original photographs available for comparison.

## 38. Product image design

Generate:

- Product specification cards
- Dimension cards using verified measurements
- Feature callouts
- Product comparison cards
- Multi-image collages
- Product highlights
- Price cards
- Promotional images
- Wholesale watermarked images
- Marketplace image presets
- Social media image presets

Provide editable templates.

## 39. Multi-product and video capture

Support experimental workflows:

- Multiple products photographed on a table
- Short product walkthrough videos
- Shelf photographs
- Bulk unassigned image uploads
- Video frame extraction
- Object detection
- Proposed individual product crops
- Product boundary detection
- Sharp frame selection
- Near-duplicate frame removal
- Candidate product association

Require human confirmation.

Do not infer accurate inventory counts from shelf photographs alone.

Document limitations involving overlapping, identical, reflective and partially visible objects.

Do not make this experimental feature a prerequisite for launch.

---

# STUDIO 3 — SUPPLIER STUDIO

## 40. Supplier management

Maintain:

- Supplier name
- Contact details
- Location
- Product categories
- Supplier product codes
- Purchase history
- Catalogue history
- Image usage permission
- Price lists
- Last update
- Associated products
- Minimum order quantity
- Lead times
- Supplier notes

Support wholesalers, manufacturers, distributors and importers.

## 41. Bulk supplier catalogue import

Support:

- PDF
- Excel
- CSV
- Word where feasible
- ZIP
- Image folders
- Price lists
- Brochures
- Scanned catalogues
- Authorised URLs
- Purchase invoices

Import wizard:

1. Upload source.
2. Select supplier.
3. Detect structure.
4. Extract product records.
5. Extract images.
6. Extract supplier codes.
7. Extract attributes and prices.
8. Map fields.
9. Detect duplicates.
10. Validate records.
11. Preview.
12. Correct uncertain mappings.
13. Approve selected records.
14. Import as drafts.
15. Review and publish.

Support:

- Multi-product PDF pages
- Product grids
- Embedded images
- OCR
- Image-to-row matching
- Spreadsheet image extraction
- Column mapping
- Reusable templates
- Incremental imports
- Error reports
- Partial recovery
- Idempotent re-import
- Import history
- Rollback

Distinguish supplier cost, MRP and retail price.

Do not overwrite verified information unintentionally.

## 42. Supplier image rights

Record:

- Image source
- Supplier
- Manufacturer
- Source URL
- Source catalogue
- Permission status
- Licence
- Permission date
- Supporting evidence
- Product association

Publish only authorised images.

Do not scrape competing retail websites without permission.

Do not bypass CAPTCHA or access controls.

Provide manual photography fallback.

## 43. Supplier self-service portal

Provide optional capabilities for suppliers to:

- Upload catalogues
- Update price lists
- Submit new products
- Provide authorised photographs
- Update product availability
- Share product specifications
- Respond to retailer enquiries

All supplier-submitted changes must follow retailer-controlled approval workflows.

---

# STUDIO 4 — INVENTORY STUDIO

## 44. Inventory management

Support:

- Existing SKU lookup
- Physical stock verification
- Warehouse location
- Store location
- Shelf location
- Available quantity
- Reserved quantity
- Damaged stock
- Display stock
- In-transit stock
- Purchase receipts
- Stock movements
- Stock transfers
- Returns
- Stock reconciliation
- Adjustment approvals
- Low-stock thresholds
- Out-of-stock handling

Distinguish product catalogue creation from physical stock receipt and inventory adjustment.

Publishing must not increase stock.

All inventory movements must be transactional, authorised and auditable.

Use an inventory ledger or equivalent robust design.

Prevent overselling across connected channels using appropriate reservation and concurrency controls.

## 45. Physical store mapping

Configure:

- Floor
- Zone
- Department
- Aisle
- Rack
- Shelf
- Bin

Example:

ZONE-A / RACK-04 / SHELF-02

Support:

- Zone-wise counts
- Completion percentages
- Pending shelves
- Assigned employees
- Last verification
- Inventory discrepancies
- QR labels
- Shelf scanning

Scanning a shelf QR code should associate the current cataloguing session with that location.

## 46. Pricing management

Support:

- Purchase cost
- Landed cost
- MRP
- Selling price
- Online price
- In-store price
- Wholesale price
- Promotional price
- Minimum acceptable price
- Gross margin
- Markup
- Taxes
- Shipping cost
- Packaging cost
- Channel fees

Implement:

- Category margin rules
- Supplier pricing rules
- Price rounding
- Bulk updates
- Minimum margin validation
- Approval thresholds
- Price history
- Channel-specific pricing
- Currency conversion configuration

Never publish inferred prices without approval.

Do not hardcode unverified tax or legal rules.

## 47. Inventory intelligence

Identify:

- Slow-moving products
- Dead stock
- Excess inventory
- Fast-selling products
- High-margin products
- Low-margin products
- Seasonal inventory
- Reorder candidates
- Products with declining sales
- Stock discrepancies
- Inventory ageing
- Potential bundle candidates

Recommend appropriate actions based on verified data.

Clearly disclose the assumptions behind forecasts.

## 48. Clearance and inventory-driven marketing

Generate campaign suggestions for:

- Products unsold for configurable periods
- Excess stock
- Seasonal clearance
- Slow-moving categories
- High-margin products
- Product bundles
- Newly arrived stock

Enforce minimum selling price and margin constraints.

Pause or flag campaigns for unavailable products.

Never automatically discount products without authorised rules or approval.

## 49. Permanent new-stock workflow

Implement:

Purchase receipt → Existing SKU check → Stock verification → Photography if required → AI processing → Product verification → Price approval → Publishing → Shelf placement.

Integrate with goods receipt functionality.

Report newly received products not ready for online sale.

Prevent future accumulation of uncatalogued inventory.

---

# STUDIO 5 — WHATSAPP COMMERCE STUDIO

## 50. WhatsApp catalogue creation

Allow retailers to generate catalogues based on:

- Selected products
- Categories
- Price ranges
- Brands
- Suppliers
- New arrivals
- Bestsellers
- Festivals
- Customer segments
- Wholesale collections
- Clearance collections
- Available inventory

Generate:

- Shareable product links
- Shareable catalogue links
- Product cards
- PDF catalogues
- Image collections
- WhatsApp-friendly descriptions
- Shopping cart links
- Enquiry links
- QR codes

## 51. Free manual WhatsApp mode

Provide functionality without requiring paid WhatsApp APIs:

- Download catalogue
- Copy product description
- Copy promotional message
- Export product images
- Export WhatsApp Status images
- Generate click-to-chat links
- Generate prefilled order enquiry messages
- Use device sharing capabilities
- Manually share catalogues

This mode must remain available independently of Meta API approval.

## 52. Official WhatsApp Business integration

Evaluate current official Meta WhatsApp Business Platform and Commerce capabilities.

Support where permitted:

- Business account connection
- Product catalogue connection
- Catalogue synchronisation
- Product messages
- Multi-product messages
- Approved message templates
- Incoming customer enquiries
- Conversation management
- Order requests
- Delivery notifications
- Supported messaging analytics

Implement:

- OAuth or supported authentication
- Credential management
- Webhook verification
- Rate-limit handling
- Template approval status
- Consent tracking
- Opt-out management
- Delivery status
- Cost estimation

Do not use unofficial browser automation, session hijacking or unsupported bulk messaging libraries.

Do not claim every WhatsApp Business App catalogue can be automatically synchronised.

Actual functionality must be based on verified account eligibility, API support and permissions.

## 53. WhatsApp customer commerce

Support:

- Product enquiries
- Customer product selections
- Cart requests
- Order requests
- Payment links
- Order confirmation
- Delivery updates
- Customer support
- Related product suggestions
- Repeat purchase suggestions
- Human handoff

AI customer responses must use verified product data.

Do not invent stock, delivery dates, prices or policies.

## 54. WhatsApp marketing campaigns

Support:

- Customer segmentation
- Consent-based promotional campaigns
- Festival campaigns
- New arrival announcements
- Clearance campaigns
- Customer-specific catalogues
- Campaign scheduling where supported
- Message previews
- Approval workflows
- Opt-out handling
- Supported delivery and engagement analytics

Respect applicable platform messaging windows, template requirements and charges.

Never send unsolicited bulk marketing messages.

---

# STUDIO 6 — DESIGN STUDIO

## 55. Retail graphic design editor

Build an editable design tool specifically for retailers.

Support:

- Drag-and-drop canvas
- Text
- Shapes
- Images
- Product images
- Layers
- Alignment
- Guides
- Grouping
- Resizing
- Rotation
- Cropping
- Transparency
- Backgrounds
- Gradients
- Shadows
- Undo and redo
- Autosave
- Version history
- Template editing

Evaluate Fabric.js, Konva.js or suitable alternatives.

Store editable design documents, not only rendered images.

## 56. AI poster generation

Generate editable:

- Sale posters
- Festival posters
- New arrival posters
- Product posters
- Store opening posters
- Anniversary posters
- Clearance posters
- Discount banners
- Product comparison graphics
- Price lists
- Flyers
- Business cards
- Brochures
- Shelf signage
- Window signage
- Website banners

Automatically apply the tenant's brand identity.

Generate accurate prices from verified product data.

## 57. Design templates

Create templates for:

- Instagram posts
- Instagram stories
- Facebook posts
- WhatsApp Status
- YouTube thumbnails
- Website banners
- Digital displays
- A4 posters
- A3 posters
- Flyers
- Product labels
- Business cards
- QR-code signage

Support custom dimensions.

Provide high-resolution export.

Support print bleed, safe margins and suitable colour workflows where technically feasible.

## 58. AI-assisted design generation

Allow users to describe designs in natural language.

Example:

"Create a premium Diwali poster for Abhis Corner featuring five brass idols, with warm gold colours and verified product prices."

Generate editable layouts using selected products.

Support:

- Automatic layout
- Colour recommendations
- Typography suggestions
- Product placement
- Background generation
- Brand consistency
- Multiple variations
- Accessibility checks

Do not use copyrighted fonts, graphics or templates without appropriate commercial permissions.

---

# STUDIO 7 — VIDEO STUDIO

## 59. Automated retail video creation

Allow users to select products and generate:

- Product slideshow videos
- New arrival reels
- Festival videos
- Product showcase videos
- Clearance sale videos
- Store introduction videos
- Promotional advertisements
- Product comparison videos
- Catalogue videos
- Customer education videos

Use existing product photographs and videos.

## 60. Video editing engine

Support:

- Timeline
- Scenes
- Image layers
- Video clips
- Text overlays
- Product prices
- Transitions
- Pan and zoom
- Animated titles
- Captions
- Subtitles
- Brand intro
- Brand outro
- Voice-over
- Background music
- Audio volume
- Preview
- Rendering
- Multiple aspect ratios
- Resolution presets
- Export

Evaluate FFmpeg and Remotion for programmatic rendering.

Do not make expensive generative video APIs mandatory.

## 61. AI video script and storyboard generation

Generate:

- Hooks
- Short promotional scripts
- Product sequences
- Storyboards
- Voice-over scripts
- Captions
- Calls to action
- Video titles
- Descriptions
- Hashtags

Support different video lengths and marketing objectives.

## 62. Voice-over and music

Support:

- Local text-to-speech where commercially permissible
- Multiple languages
- Voice selection
- Speech speed
- Subtitle generation
- User-uploaded voice recordings
- Licensed music
- Royalty-free music with verified terms

Do not clone a person's voice without appropriate consent.

Maintain audio asset licensing information.

## 63. Video export and rendering

Support:

- Vertical videos
- Square videos
- Landscape videos
- Instagram Reels
- YouTube Shorts
- WhatsApp Status
- Facebook videos
- Website videos

Use background rendering jobs.

Support progress, retry, cancellation and preview.

Track storage and rendering resource consumption.

---

# STUDIO 8 — CATALOGUE STUDIO

## 64. Digital catalogue generator

Generate catalogues from the central product database.

Selection criteria:

- Category
- Subcategory
- Brand
- Supplier
- Price range
- Occasion
- Stock availability
- New arrivals
- Bestsellers
- Wholesale products
- Customer type
- Selected products

## 65. Catalogue output formats

Support:

- Professional PDF
- Printable booklets
- Interactive web catalogues
- Digital flipbooks
- Shareable URLs
- QR catalogues
- Excel price lists
- CSV exports
- Image collections
- WhatsApp-friendly catalogues

Support large catalogues containing hundreds or thousands of products.

Use asynchronous generation.

## 66. Catalogue design

Provide:

- Cover pages
- Table of contents
- Category dividers
- Product grids
- Product detail layouts
- Price tables
- Product images
- Page numbering
- Brand logo
- Contact information
- Terms
- QR codes
- Watermarks
- Wholesale pricing
- Retail pricing
- Customer-specific pricing where authorised

Allow editable templates.

## 67. Live and static catalogues

Support:

- Static snapshot catalogues
- Live web catalogues
- Versioned catalogues
- Scheduled refresh
- Expiry dates
- Private catalogue links
- Password-protected catalogues
- Customer-specific access

Clearly distinguish historical catalogue prices from current prices.

---

# STUDIO 9 — STOREFRONT STUDIO

## 68. Instant online store builder

Allow any retailer to create an online store without technical knowledge.

Support:

- Store themes
- Custom branding
- Product pages
- Category pages
- Search
- Filters
- Product variants
- Product availability
- Shopping cart
- Wishlist
- Checkout
- Customer accounts
- Guest checkout
- WhatsApp ordering
- Contact information
- Store policies
- Custom domains
- Platform subdomains or paths

## 69. Storefront page builder

Provide editable:

- Homepage
- About page
- Contact page
- Collection pages
- Promotional landing pages
- Festival pages
- New arrival pages
- Clearance pages
- FAQ pages
- Policy pages

Support reusable sections and responsive previews.

## 70. Commerce engine

Implement:

- Cart
- Checkout
- Order creation
- Order status
- Payment status
- Inventory reservation
- Order cancellation
- Returns
- Refund tracking
- Coupons
- Promotions
- Shipping options
- Delivery zones
- Store pickup
- Local delivery
- Order notifications

Integrate payment providers through verified adapters.

Never store raw card details unnecessarily.

Verify payment webhooks.

Prevent duplicate order creation.

## 71. QR code commerce

Generate QR codes for:

- Products
- Shelves
- Categories
- Collections
- Promotions
- Storefronts
- Catalogues
- Business cards
- Shopping bags
- Invoices
- Store counters

Allow scan analytics where privacy-compliant.

Support printable QR labels.

## 72. Incremental launch planner

Support launch milestones:

- First 100 products
- First 500 products
- First 1,500 products
- First 5,000 products
- First 10,000 products
- Complete catalogue

Prioritise:

- Fast-selling products
- High-margin products
- Attractive products
- Seasonal products
- Products with authorised supplier images
- Products with complete inventory
- Products with reliable shipping information
- Products easy to photograph

Provide launch readiness checklists.

Do not require all 15,000 products before launching.

---

# STUDIO 10 — SOCIAL STUDIO

## 73. Social media content generation

Generate platform-specific content for:

- Instagram
- Facebook
- YouTube
- WhatsApp
- Google Business Profile where supported
- Pinterest
- LinkedIn where relevant
- Other approved channels

Generate:

- Captions
- Headlines
- Hashtags
- Product descriptions
- Calls to action
- Short scripts
- Promotional messages
- Stories
- Carousel content

Support multilingual content.

## 74. Social media account management

Support:

- Multiple social accounts
- Account connection
- OAuth
- Token refresh
- Permission validation
- Connection health
- Account disconnection
- Role-based access

Use official APIs.

Never store account passwords for unofficial automation.

## 75. Social publishing

Support where APIs permit:

- Draft posts
- Content previews
- Scheduling
- Approval
- Publication
- Partial failure handling
- Retry
- Publication history
- Engagement metrics

Provide manual export and sharing when direct publishing is unavailable.

Do not represent unsupported publishing features as operational.

## 76. Content calendar

Provide:

- Daily view
- Weekly view
- Monthly view
- Campaign view
- Channel view
- Drag-and-drop scheduling
- Content status
- Approval status
- Asset references
- Publication history

Allow users to generate a complete monthly content plan.

---

# STUDIO 11 — CAMPAIGN STUDIO

## 77. AI marketing campaign generator

Allow a retailer to select:

- Campaign objective
- Products
- Audience
- Budget
- Duration
- Channels
- Brand style
- Languages
- Offer rules

Generate:

- Campaign strategy
- Posters
- Social posts
- WhatsApp messages
- Product catalogues
- Promotional videos
- Email content
- Website banners
- Landing page content
- Publication schedule
- Calls to action

Keep all campaign assets linked to the campaign.

## 78. Festival and seasonal calendar

Support configurable calendars for:

- Sankranti
- Republic Day
- Valentine's Day
- Maha Shivaratri
- Holi
- Ugadi
- Mother's Day
- Father's Day
- Raksha Bandhan
- Independence Day
- Ganesh Chaturthi
- Navaratri
- Dussehra
- Diwali
- Christmas
- New Year
- Regional festivals
- International holidays
- Business anniversaries

Use reliable date sources.

Do not hardcode incorrect annual festival dates.

Suggest relevant products based on actual inventory.

## 79. Campaign management

Support:

- Campaign drafts
- Approval
- Scheduling
- Audience selection
- Channel selection
- Asset generation
- Publication
- Budget tracking
- Campaign status
- Performance measurement
- Campaign duplication
- Campaign comparison
- Campaign archiving

## 80. Email and SMS marketing

Support:

- Email templates
- Product newsletters
- Promotional emails
- Customer segmentation
- Consent-based campaigns
- Unsubscribe
- Bounce handling
- Delivery analytics
- SMS content generation
- Supported SMS provider integration

Respect applicable consent, messaging and privacy requirements.

For Indian SMS integrations, account for applicable provider and DLT requirements.

Do not introduce mandatory paid messaging dependencies.

---

# STUDIO 12 — ADVERTISING STUDIO

## 81. AI advertising creative generation

Generate:

- Meta ad creatives
- Instagram advertisements
- Google advertising copy
- Product carousel creatives
- Display banners
- Video advertisements
- Local store promotions
- Retargeting creatives
- Multiple creative variations

Use verified product information.

## 82. Advertising campaign planner

Support:

- Campaign objectives
- Audience suggestions
- Geographic targeting suggestions
- Budget planning
- Campaign duration
- Creative selection
- Landing page selection
- Product selection
- Expected performance assumptions

Clearly distinguish estimates from actual results.

Do not promise advertising outcomes.

## 83. Advertising integrations

Evaluate official advertising APIs.

Support where authorised:

- Account connection
- Campaign draft creation
- Creative upload
- Budget configuration
- Campaign activation
- Campaign pause
- Reporting

Require explicit approval before activating paid advertisements or increasing expenditure.

Implement spending limits.

## 84. Advertising analytics

Track supported metrics:

- Impressions
- Reach
- Clicks
- Click-through rate
- Cost per click
- Conversions
- Cost per acquisition
- Advertising spend
- Revenue attribution
- Return on advertising spend
- Contribution margin

Document attribution limitations.

Support A/B testing recommendations.

---

# STUDIO 13 — MARKETPLACE STUDIO

## 85. Multichannel product publishing

Build an adapter-based integration framework.

Evaluate:

- Abhixo
- Shopify
- WooCommerce
- Amazon
- Flipkart
- Meesho
- ONDC ecosystem participants
- Meta Commerce
- Google Merchant Center
- Other approved marketplaces

Support:

- Channel accounts
- Product mappings
- Category mappings
- Attribute mappings
- Image requirements
- Channel-specific pricing
- Inventory synchronisation
- Publication
- Unpublication
- Status monitoring
- Error handling

Actual integrations depend on seller eligibility, platform approval, credentials and API availability.

## 86. Channel-specific validation

Validate:

- Required product attributes
- Product identifiers
- Image dimensions
- Image rules
- Title requirements
- Description requirements
- Category restrictions
- Pricing rules
- Shipping requirements
- Product compliance

Provide clear correction instructions.

## 87. Abhixo integration

Abhixo must be the first external integration.

Retailviya must remain independent.

Implement a secure integration contract covering:

- Product synchronisation
- Variant synchronisation
- Image synchronisation
- Category mapping
- Price synchronisation
- Inventory synchronisation
- Order import
- Order status updates
- Product publication
- Product unpublication
- Webhooks
- Error reconciliation

Support:

- Initial full synchronisation
- Incremental updates
- Idempotent operations
- External identifier mapping
- Conflict detection
- Retry
- Audit history

Before modifying Abhixo:

- Inspect its repository.
- Read its CLAUDE.md.
- Identify existing APIs.
- Identify existing product and inventory structures.
- Establish source-of-truth ownership.
- Document integration boundaries.
- Obtain approval for material production changes.

Never create circular synchronisation loops.

Define which system owns each field.

## 88. Marketplace order management

Where supported, import:

- Orders
- Order items
- Customer information permitted by the platform
- Fulfilment status
- Cancellation
- Returns
- Refund status
- Channel fees

Normalise orders without discarding channel-specific identifiers.

Respect marketplace restrictions on customer data reuse.

---

# STUDIO 14 — CUSTOMER STUDIO

## 89. Retail CRM

Maintain:

- Customer profiles
- Contact details
- Purchase history
- Enquiries
- Preferences
- Wishlists
- Customer notes
- Customer type
- Loyalty status
- Consent status
- Communication history

Support customer search and duplicate detection.

Do not merge customer records solely on uncertain name similarity.

## 90. Customer segmentation

Support:

- New customers
- Repeat customers
- High-value customers
- Wholesale customers
- Retail customers
- Inactive customers
- Category interests
- Purchase frequency
- Purchase value
- Opted-in marketing audiences

Allow rule-based and AI-assisted segments.

Avoid sensitive or discriminatory profiling.

## 91. Loyalty and referrals

Support:

- Loyalty points
- Reward rules
- Membership tiers
- Coupons
- Referral codes
- Referral rewards
- Reward redemption
- Expiry rules
- Transaction history

Prevent duplicate rewards and abuse.

## 92. Customer engagement

Support:

- Birthday reminders
- Anniversary reminders
- Follow-up tasks
- Customer-specific catalogues
- Repeat purchase reminders
- Abandoned cart recovery
- Feedback requests
- Customer service enquiries
- Customer satisfaction tracking

Require appropriate consent for promotional communication.

## 93. AI customer assistant

Provide an optional product enquiry assistant.

Answer using verified:

- Product information
- Prices
- Availability
- Store hours
- Shipping policies
- Return policies
- Order status

Support multilingual responses.

Escalate uncertain enquiries to employees.

Do not fabricate business commitments.

---

# STUDIO 15 — INTELLIGENCE STUDIO

## 94. AI business advisor

Create a conversational assistant grounded in authorised tenant data.

Support questions such as:

- Which products should I promote today?
- Which products have not sold for six months?
- Which categories are most profitable?
- Which products need replenishment?
- Create a catalogue of gifts below INR 500.
- Generate a clearance campaign.
- Which products should I stop purchasing?
- Which marketing campaigns are performing well?
- How can I reduce inventory holding costs?
- What should I do this week to improve sales?

Use retrieval over structured business data and authorised documents.

Show supporting metrics and sources.

Do not invent business statistics.

## 95. AI marketing manager

Generate daily and weekly recommendations based on:

- Product catalogue
- Inventory
- Sales
- Customer segments
- Upcoming festivals
- Campaign performance
- New arrivals
- Slow-moving stock
- Margin constraints

Generate proposed tasks and marketing assets.

Require approval before external publication or spending.

## 96. Forecasting and recommendations

Support:

- Demand forecasting
- Inventory forecasting
- Seasonal trends
- Sales forecasts
- Reorder suggestions
- Product bundle suggestions
- Marketing prioritisation
- Campaign recommendations

Use appropriate statistical methods before introducing unnecessarily complex AI.

Display confidence intervals or uncertainty where feasible.

Evaluate forecasts against historical results.

---

# STUDIO 16 — WORKFORCE STUDIO

## 97. Employee assignments

Allow managers to assign work by:

- Category
- Supplier
- Store
- Warehouse
- Zone
- Rack
- Shelf
- Product batch
- Priority
- Task type

Support:

- Individual assignments
- Team assignments
- Daily targets
- Deadlines
- Task status
- Reassignment
- Comments
- Completion evidence

## 98. Employee productivity

Track:

- Products photographed
- Products submitted
- Products approved
- Products rejected
- Rework count
- Missing information
- Active work sessions
- Assigned tasks
- Completed tasks
- Average processing time
- Quality acceptance rate
- Catalogue import productivity
- Publishing productivity

Measure quality-approved outcomes, not simply photographs taken.

Do not implement covert recording, hidden screenshots or unrelated employee surveillance.

## 99. Employee training centre

Provide tutorials covering:

- Starting work sessions
- Barcode scanning
- Product photography
- Reflective products
- Transparent products
- Multiple views
- Price entry
- Stock verification
- Products without barcodes
- Correcting AI suggestions
- Duplicate warnings
- Approval submission
- Returning products to shelves

Support:

- Simple language
- Visual instructions
- Interactive tutorials
- Practice mode
- Training completion
- English
- Kannada
- Telugu
- Hindi

Generate a printable one-page photography station SOP.

## 100. Three-day pilot programme

Create a configurable pilot using 200–300 representative products.

Include different product categories and photography difficulty levels.

Measure:

- Photography time
- AI processing time
- Verification time
- Successful products per employee
- Recognition accuracy
- OCR accuracy
- Background removal quality
- Duplicate detection accuracy
- Rework percentage
- Owner review time
- Cost per approved product

Generate a pilot report.

Use measured results to revise staffing, throughput and cost forecasts.

---

# STUDIO 17 — ANALYTICS STUDIO

## 101. Operational analytics

Provide:

- Daily cataloguing performance
- Weekly progress
- Monthly progress
- Category completion
- Employee productivity
- Employee quality
- Rework trends
- AI processing performance
- AI accuracy
- Supplier import success
- Duplicate detection
- Inventory discrepancies
- Product completeness
- Image quality
- Publishing success
- Cost per approved product
- Remaining work
- Launch readiness

## 102. Commerce analytics

Provide:

- Revenue
- Orders
- Average order value
- Product sales
- Category sales
- Store performance
- Channel performance
- Gross margin
- Returns
- Refunds
- Customer acquisition
- Repeat purchases
- Inventory turnover
- Inventory ageing
- Product profitability

Use consistent definitions and explain metric calculations.

## 103. Marketing analytics

Provide supported:

- Campaign performance
- Social engagement
- Catalogue views
- Product link clicks
- QR scans
- Conversion rates
- Marketing spend
- Advertising performance
- Customer acquisition cost
- Return on advertising spend
- Revenue attribution

Do not fabricate unavailable external metrics.

## 104. Cataloguing budget calculator

Inputs:

- Estimated total products
- Existing catalogued products
- Employees
- Employee salary
- Working days
- Products completed per employee per day
- Supplier image coverage
- Equipment cost
- Rework rate
- AI capacity
- Approval capacity
- Supplier import verification effort

Outputs:

- Products requiring photography
- Working days
- Estimated completion date
- Labour cost
- Equipment cost
- Total estimated cost
- Cost per approved product
- Required throughput
- Bottleneck identification

Initial editable assumptions:

- Total products: 15,000
- Employees: 2
- Products per employee per day: 70
- Salary per employee: INR 14,000/month
- Supplier catalogue coverage: 20%
- Working days per month: 26

These are planning assumptions, not guaranteed results.

Use actual pilot data to update forecasts.

## 105. Report exports

Support:

- CSV
- Excel
- PDF
- Printable reports
- Scheduled report generation where configured

Apply tenant and role-based permissions to every export.

---

# STUDIO 18 — AUTOMATION STUDIO

## 106. Visual workflow automation

Build a configurable workflow engine.

Support:

- Triggers
- Conditions
- Actions
- Delays
- Schedules
- Approval steps
- Branching
- Retry
- Error handling
- Workflow versions
- Execution history
- Test mode

Evaluate native orchestration before adopting third-party automation engines.

## 107. Retail automation templates

Provide templates such as:

- New product received → Create catalogue task.
- Photography completed → Start AI processing.
- AI processing completed → Request verification.
- Product approved → Prepare publication.
- Product published → Generate social content.
- New arrival collection → Prepare WhatsApp catalogue.
- Low stock → Notify manager.
- Out of stock → Flag active campaigns.
- Slow-moving stock → Propose clearance campaign.
- Upcoming festival → Prepare marketing assets.
- Customer opted in → Add to permitted segment.
- Campaign completed → Generate performance report.
- Daily work completed → Generate owner summary.
- AI worker offline → Notify administrator.
- Import failed → Create correction task.

## 108. Automation governance

Require:

- Role-based access
- Spending limits
- Publication approvals
- Consent validation
- Execution quotas
- Loop prevention
- Idempotency
- Audit history
- Emergency pause
- Workflow disable
- Manual override

Prevent automation from causing uncontrolled messaging, publication or financial expenditure.

---

# STUDIO 19 — BRAND STUDIO

## 109. Brand identity management

Maintain:

- Brand name
- Logo
- Brand colours
- Typography
- Tagline
- Brand voice
- Contact information
- Website
- Social handles
- Store locations
- Watermarks
- Product photography style
- Marketing style

Support multiple brands per tenant where allowed.

## 110. Brand asset library

Maintain:

- Logos
- Fonts
- Icons
- Images
- Backgrounds
- Templates
- Videos
- Audio
- Brand guidelines
- Licensed assets

Record usage permissions and licences.

## 111. Brand consistency engine

Automatically apply brand settings to:

- Product images
- Catalogues
- Posters
- Videos
- Social posts
- Email templates
- Storefronts
- QR signage
- Advertising creatives

Allow authorised overrides.

Maintain template version history.

---

# STUDIO 20 — OWNER COMMAND CENTRE

## 112. Mobile owner dashboard

Create a responsive command centre that allows owners to manage the business remotely.

Display:

- Today's cataloguing progress
- Employee productivity
- Products awaiting approval
- Quality issues
- Inventory discrepancies
- Supplier imports
- Failed AI jobs
- Published products
- Category completion
- Estimated remaining days
- Estimated remaining cost
- Current bottlenecks
- AI worker status
- GPU health
- Storage health
- Orders
- Sales
- Marketing campaigns
- Advertising spend
- Customer enquiries
- Business alerts

## 113. Remote owner actions

Allow:

- Approve products
- Reject products
- Edit prices
- Assign tasks
- Change priorities
- Pause publishing
- Approve batches
- Retry jobs
- Request additional photographs
- Review duplicates
- Review stock discrepancies
- Approve marketing assets
- Approve campaigns
- Pause campaigns
- Review advertising budgets
- Manage employees
- Manage integrations

## 114. Daily AI business briefing

Generate a concise daily summary containing:

- What happened today
- Products completed
- Products approved
- Sales performance
- Inventory issues
- Employee progress
- Marketing performance
- Pending decisions
- Recommended actions
- Tomorrow's priorities

Make every recommendation traceable to actual business data.

Support configurable delivery through in-app notifications and authorised external channels.

---

# PART D — SAAS COMMERCIALISATION

## 115. Subscription and entitlement engine

Implement configurable plans.

Initial pricing hypotheses:

### Free

- INR 0/month
- Up to 50 products
- Basic catalogue generation
- Manual WhatsApp sharing
- Basic storefront
- Limited AI capabilities
- One employee

### Starter

- INR 299/month
- Up to 500 products
- Marketing studio
- Basic CRM
- Two employees
- Limited AI and video generation

### Professional

- INR 799/month
- Up to 5,000 products
- Advanced AI photography
- Video generation
- CRM
- Five employees
- Selected marketplace integrations
- Advanced analytics

### Business

- INR 1,499/month
- Up to 25,000 products
- Fifteen employees
- Advanced automation
- Advanced integrations
- Multi-store capabilities subject to configuration

### Enterprise

- Configurable pricing
- Higher product limits
- Dedicated support
- Custom integrations
- Dedicated infrastructure options
- Custom AI capacity

These are hypotheses, not final commercial commitments.

All plans, prices and limits must be configurable.

Support INR and international currencies.

## 116. Feature entitlement management

Implement:

- Feature flags
- Product limits
- Employee limits
- Store limits
- Storage limits
- AI inference limits
- Video rendering limits
- Catalogue generation limits
- Integration limits
- API limits
- Automation limits
- Usage-based add-ons

Enforce entitlements server-side.

Do not rely only on hiding UI controls.

## 117. Subscription billing

Support:

- Monthly plans
- Annual plans
- Trials
- Upgrades
- Downgrades
- Cancellation
- Renewal
- Grace periods
- Coupons
- Promotional pricing
- Billing history
- Invoices
- Payment status
- Failed payment recovery
- Usage-based billing where configured

Evaluate payment providers appropriate for India and international markets.

Do not assume any provider supports every required subscription scenario.

Verify webhook signatures and idempotency.

## 118. AI cost management

Track:

- Local inference usage
- Hosted inference usage
- External API usage
- Model usage
- Image generation
- Video rendering
- Storage
- Network transfer
- Processing time
- Estimated infrastructure cost
- Cost per tenant
- Cost per feature

Support:

- Monthly budgets
- Spending limits
- Usage warnings
- Hard limits
- Local worker preference
- External provider opt-in
- Cost-aware model routing

Never silently activate a paid provider.

## 119. Tenant onboarding

Create guided onboarding:

1. Register business.
2. Configure brand.
3. Configure store.
4. Select business type.
5. Import existing products.
6. Connect local AI worker if desired.
7. Invite employees.
8. Create first product.
9. Generate first catalogue.
10. Create first WhatsApp share.
11. Create first marketing poster.
12. Launch first storefront or connect existing store.

Provide contextual help and sample data in a separate demonstration environment.

Do not mix demonstration data with production business data.

## 120. SaaS platform administration

Create a secure platform administrator console.

Support:

- Tenant management
- Subscription management
- Usage monitoring
- Infrastructure health
- AI worker health
- Feature flags
- Plan configuration
- Billing issues
- Integration health
- Abuse detection
- Support requests
- System announcements
- Audit logs
- Incident management
- Maintenance windows

Restrict access to tenant data.

Any authorised support access must be time-limited, justified and audited.

## 121. Customer support and help centre

Provide:

- Knowledge base
- Tutorials
- FAQs
- Support tickets
- Bug reports
- Feature requests
- Product feedback
- Guided troubleshooting
- System status information
- AI help assistant grounded in documentation

---

# PART E — SHARED PLATFORM CAPABILITIES

## 122. Digital asset management

Implement a central asset library.

Support:

- Original photographs
- Processed photographs
- Thumbnails
- Product videos
- Promotional videos
- Design files
- Supplier images
- PDF catalogues
- Import files
- Brand assets
- Temporary files
- Audio assets

Maintain:

- Asset versions
- Checksums
- Source
- Ownership
- Licence
- Product associations
- Campaign associations
- Creation date
- Processing history
- Retention policy

Implement deduplicated references without compromising tenant isolation.

## 123. Storage architecture

Support:

- Local filesystem development storage
- Production object storage
- S3-compatible storage where appropriate
- Signed URLs
- Authorised access
- Upload limits
- File type validation
- Safe filenames
- Temporary file cleanup
- Orphan asset detection
- Malware scanning where feasible
- EXIF privacy protection
- Backup and restoration

Forecast storage for 15,000, 50,000 and 100,000 products.

Include original images, processed images, thumbnails, videos, catalogues and backups.

Do not assume cloud storage is permanently free.

## 124. Universal search

Support:

- Product search
- SKU search
- Barcode search
- Supplier search
- Customer search
- Order search
- Catalogue search
- Campaign search
- Asset search
- Task search

Evaluate:

- Full-text search
- Semantic search
- Image similarity search
- Hybrid search
- Multilingual search

Enforce tenant and role-based access at query time.

## 125. Notifications

Support:

- Daily target achieved
- Daily target missed
- Batch completed
- Approval pending
- Inventory discrepancy
- Failed import
- AI worker offline
- AI backlog
- Low disk space
- Publishing failure
- Duplicate conflicts
- Launch milestone
- New order
- Customer enquiry
- Campaign approval
- Campaign failure
- Subscription renewal
- Usage limit warnings

Support in-app notifications.

Optional email, push and WhatsApp notifications require authorised configuration.

## 126. Internationalisation

Support:

- English
- Kannada
- Telugu
- Hindi
- Tamil
- Additional languages through translation resources

Support:

- Multiple currencies
- Multiple time zones
- Local number formats
- Date formats
- Tax configuration
- Country-specific addresses
- Measurement units
- Right-to-left layouts where needed

Do not hardcode Indian currency or formatting into core business logic.

---

# PART F — DATABASE AND API DESIGN

## 127. Database entity catalogue

Design and document appropriate entities, including the following candidates.

### SaaS and identity

- Tenant
- Organisation
- Store
- Warehouse
- User
- Role
- Permission
- UserRole
- UserStoreAccess
- SubscriptionPlan
- Subscription
- Entitlement
- UsageRecord
- BillingInvoice
- PaymentTransaction
- FeatureFlag
- TenantSettings

### Product information

- Product
- ProductVariant
- SKU
- Barcode
- Category
- CategoryAttribute
- ProductAttribute
- ProductAttributeCandidate
- ProductPrice
- PriceHistory
- ProductDescription
- ProductTranslation
- ProductChannelMapping
- ProductVersion
- ProductComplianceRecord

### Cataloguing

- CatalogProject
- CatalogBatch
- CatalogSession
- CatalogTask
- CatalogDraft
- CatalogApproval
- CatalogRejection
- CatalogCostRecord
- CatalogAuditEvent
- PublishingBatch
- PublishingResult

### AI

- AIModelRegistry
- AIWorker
- AIProcessingJob
- AIInferenceResult
- AIPromptTemplate
- AIUsageRecord
- OCRResult
- BarcodeDetection
- ImageQualityResult
- ProductEmbedding
- DuplicateCandidate
- ProductMergeHistory
- AIRecommendation
- AIModelBenchmark

### Assets and photography

- DigitalAsset
- AssetVersion
- ProductAsset
- ProductAssetVersion
- AssetLicence
- ImageProcessingHistory
- PhotographyTemplate
- PhotographySession
- VideoProject
- VideoScene
- VideoRenderJob
- DesignProject
- DesignTemplate
- DesignVersion

### Suppliers

- Supplier
- SupplierContact
- SupplierProduct
- SupplierCatalog
- SupplierCatalogImport
- SupplierCatalogRecord
- SupplierImagePermission
- SupplierPriceList
- PurchaseOrder
- PurchaseReceipt

### Inventory

- InventoryBalance
- InventoryLedger
- StockMovement
- StockReservation
- StockAdjustment
- InventoryVerification
- StockTransfer
- StoreZone
- StoreRack
- StoreShelf
- StoreBin
- ReorderRule

### Commerce

- Storefront
- StorefrontTheme
- StorefrontPage
- Cart
- CartItem
- Order
- OrderItem
- OrderPayment
- Shipment
- Return
- Refund
- Coupon
- Promotion
- ShippingRule
- TaxConfiguration

### WhatsApp and marketing

- WhatsAppAccount
- WhatsAppCatalogMapping
- MessageTemplate
- CustomerConversation
- Message
- MarketingConsent
- MarketingCampaign
- CampaignAsset
- CampaignAudience
- CampaignSchedule
- CampaignResult
- SocialAccount
- SocialPost
- SocialPublication
- AdvertisingAccount
- AdvertisingCampaign
- AdvertisingCreative
- AdvertisingSpend
- FestivalEvent

### Catalogue documents

- DigitalCatalog
- CatalogTemplate
- CatalogVersion
- CatalogProduct
- CatalogShareLink
- QRCode
- QRScanEvent

### CRM

- Customer
- CustomerContact
- CustomerSegment
- CustomerSegmentMember
- CustomerPreference
- CustomerEnquiry
- CustomerInteraction
- LoyaltyAccount
- LoyaltyTransaction
- Referral
- Wishlist

### Workforce

- EmployeeProfile
- EmployeeWorkAssignment
- EmployeeWorkSession
- EmployeeProductivityRecord
- TrainingModule
- TrainingCompletion
- DailyTarget

### Automation and integrations

- WorkflowDefinition
- WorkflowVersion
- WorkflowExecution
- WorkflowStepExecution
- IntegrationConnection
- IntegrationCredentialReference
- ExternalEntityMapping
- IntegrationSyncJob
- WebhookEvent
- IntegrationError

### Governance and operations

- AuditEvent
- Notification
- NotificationPreference
- SupportTicket
- SecurityEvent
- DataExportJob
- DataDeletionRequest
- SystemHealthRecord

These are conceptual candidates.

Do not blindly create a table for every name.

Normalise the design appropriately and avoid unnecessary duplication.

Document:

- Entity relationships
- Primary keys
- Foreign keys
- Unique constraints
- Tenant associations
- Indexes
- Transaction boundaries
- Lifecycle rules
- Retention policies

## 128. Database migrations

Implement:

- Versioned migrations
- Migration validation
- Backup before destructive changes
- Rollback or forward-recovery strategy
- Data integrity checks
- Test migration execution
- Production migration documentation

Never modify production data destructively without approval.

## 129. API architecture

Design versioned APIs for:

- Authentication
- Tenants
- Users
- Products
- Variants
- Inventory
- Suppliers
- Cataloguing
- AI jobs
- Assets
- Photography
- Designs
- Videos
- Catalogues
- WhatsApp
- Storefronts
- Orders
- Customers
- Campaigns
- Social media
- Advertising
- Marketplaces
- Employees
- Analytics
- Automation
- Subscriptions
- Administration

Implement:

- Pagination
- Filtering
- Sorting
- Validation
- Consistent errors
- Idempotency
- Rate limits
- Authorisation
- OpenAPI documentation
- API versioning
- Correlation identifiers

## 130. Integration architecture

Use adapter interfaces.

Each integration should support:

- Connection configuration
- Authentication
- Credential rotation
- Permission validation
- Health checks
- Rate-limit handling
- Request retries
- Webhook verification
- Event deduplication
- Synchronisation history
- Error reconciliation
- Disconnection
- Capability discovery

Distinguish:

- Implemented
- Configured
- Connected
- Tested
- Verified
- Unsupported
- Blocked

Never claim an integration works merely because its configuration screen exists.

---

# PART G — UI/UX AND MOBILE EXPERIENCE

## 131. Premium design requirements

Create a professional, elegant, bright enterprise-grade application.

Avoid:

- Generic AI-generated dashboards
- Excessive gradients
- Excessive rounded cards
- Random colours
- Unnecessary animations
- Decorative charts without purpose
- Oversized empty sections
- Inconsistent spacing
- Confusing navigation

Use:

- Professional typography
- Clear hierarchy
- Consistent design tokens
- Accessible contrast
- Responsive layouts
- Efficient tables
- Meaningful charts
- Clear action buttons
- Useful empty states
- Loading states
- Skeleton loaders where appropriate
- Keyboard accessibility
- Contextual help

## 132. Role-specific experiences

### Employee mobile application

Prioritise:

- Photography
- Barcode scanning
- Voice entry
- Stock verification
- Assigned tasks
- Offline capture
- Minimal navigation
- Large controls

### Catalogue reviewer

Prioritise:

- Spreadsheet-style review
- Image comparison
- AI confidence
- Missing fields
- Bulk corrections
- Approval

### Marketing manager

Prioritise:

- Campaign calendar
- Graphic design
- Video generation
- Social publishing
- WhatsApp catalogues
- Performance analytics

### Business owner

Prioritise:

- Sales
- Progress
- Pending approvals
- Inventory intelligence
- Employee performance
- Marketing recommendations
- Remote actions

### Platform administrator

Prioritise:

- Tenant management
- Billing
- Security
- Infrastructure
- Integration health
- Support

## 133. Required application screens

Create complete screens for all 20 studios.

Include at minimum:

- Landing page
- Pricing page
- Registration
- Login
- Onboarding
- Tenant dashboard
- Product master
- Product detail
- Express photography
- Advanced photography
- Image editor
- AI queue
- Product verification
- Bulk review
- Duplicate comparison
- Supplier management
- Supplier import wizard
- Inventory dashboard
- Stock ledger
- Store mapping
- Pricing management
- WhatsApp catalogue builder
- WhatsApp campaign manager
- Graphic design editor
- Template library
- Video editor
- Video rendering queue
- PDF catalogue builder
- Digital catalogue viewer
- Storefront builder
- Storefront preview
- Order management
- Social media calendar
- Social content editor
- Campaign planner
- Advertising planner
- Marketplace connections
- Channel publication dashboard
- Customer profiles
- Customer segmentation
- Loyalty management
- AI business assistant
- Employee assignments
- Employee performance
- Training centre
- Analytics
- Budget calculator
- Workflow builder
- Automation execution history
- Brand settings
- Asset library
- Owner command centre
- Subscription management
- Billing
- AI model management
- Local worker management
- System health
- Notifications
- Audit logs
- Platform administration
- Support centre

Every visible action must have meaningful functionality or be clearly marked unavailable.

---

# PART H — SECURITY, PRIVACY AND COMPLIANCE

## 134. Application security

Implement:

- Strong authentication
- Role-based authorisation
- Least privilege
- Tenant isolation
- Secure sessions
- CSRF protection where applicable
- XSS protection
- SQL injection prevention
- Input validation
- API rate limits
- Secure file uploads
- Secure secret management
- Encryption in transit
- Appropriate encryption at rest
- Dependency scanning
- Security headers
- Audit logging
- Brute-force protection

Use established security standards.

## 135. File and import security

Treat uploaded files as untrusted.

Protect against:

- Malicious PDFs
- Malicious spreadsheets
- ZIP bombs
- Path traversal
- Unsupported file types
- Oversized uploads
- Image decompression bombs
- Embedded scripts
- Malware
- SSRF through URL imports

Use isolated processing where appropriate.

## 136. AI security

Treat supplier documents, OCR text, images and imported metadata as untrusted data.

Prevent:

- Prompt injection
- Cross-tenant context leakage
- Unauthorised tool execution
- Arbitrary command execution
- Credential exposure
- Unauthorised database updates
- Financial manipulation
- Unauthorised publication

AI outputs must pass application-level validation.

## 137. Customer privacy

Implement:

- Consent management
- Privacy settings
- Data export
- Data deletion workflows
- Data retention
- Marketing opt-out
- Access logging
- Data minimisation
- Restricted customer information
- Secure integration credential handling

Evaluate applicable Indian privacy requirements and international requirements such as GDPR where relevant.

Do not claim legal certification merely because technical controls exist.

## 138. Indian retail and e-commerce readiness

Support applicable product information:

- MRP
- Selling price
- Net quantity
- Manufacturer
- Importer
- Country of origin
- Consumer care details
- GST
- HSN
- Product warnings
- Age restrictions
- Safety information
- Product dimensions
- Package dimensions
- Shipping weight

Provide category-specific compliance validation.

Evaluate applicable consumer protection, packaged commodity, taxation and product-specific obligations.

Do not fabricate missing information.

Do not hardcode unverified legal rules.

## 139. Intellectual property governance

Maintain records for:

- Supplier photographs
- Product images
- Fonts
- Graphic templates
- Music
- Voice assets
- AI models
- Generated marketing assets
- Third-party libraries

Verify commercial usage rights.

Provide takedown and asset removal workflows.

Do not generate fake brand endorsements or unauthorised celebrity advertising.

---

# PART I — PERFORMANCE, TESTING AND OPERATIONS

## 140. Performance requirements

Design for:

- 15,000 initial products
- Growth to 100,000 products for appropriately provisioned tenants
- Multiple images per product
- Multiple concurrent employees
- Large supplier catalogues
- Thousands of queued jobs
- Large PDF catalogues
- Video rendering workloads
- Efficient bulk review
- Fast product lookup
- Reliable asynchronous processing

Define measurable performance targets after baseline benchmarking.

Do not claim untested throughput.

## 141. AI hardware benchmarking

Benchmark actual RTX 3060 performance for:

- OCR latency
- Barcode extraction
- Background removal
- Vision recognition
- Description generation
- Embedding generation
- Image generation
- Video rendering
- GPU memory usage
- CPU usage
- Images processed per hour
- Products processed per hour

Measure end-to-end throughput including human verification.

Identify the real bottleneck.

## 142. Testing strategy

Implement:

- Unit tests
- Integration tests
- API contract tests
- Database migration tests
- Authorisation tests
- Tenant isolation tests
- AI output validation tests
- OCR tests
- Barcode tests
- Image-processing tests
- Supplier import tests
- Duplicate detection tests
- Inventory tests
- Publishing tests
- Mobile camera tests
- Offline tests
- Worker recovery tests
- Billing tests
- Subscription entitlement tests
- Workflow automation tests
- Marketing approval tests
- Payment webhook tests
- Integration tests
- Security tests
- Performance tests
- Accessibility tests
- End-to-end tests

## 143. Mandatory realistic test scenarios

Test:

- Product without barcode
- Identical packaging
- Similar products with different colours
- Duplicate supplier catalogue
- Incorrect OCR price
- Transparent glass
- Reflective brass statue
- Poorly lit image
- Missing dimensions
- Damaged product
- Incorrect stock
- Interrupted upload
- Offline mobile capture
- AI worker shutdown
- GPU out-of-memory
- Corrupt PDF
- Malicious document
- Publication failure
- Concurrent stock updates
- Duplicate submission
- Cross-tenant product access
- Cross-tenant asset access
- Expired subscription
- Duplicate payment webhook
- Invalid advertising budget
- Revoked social account
- Failed WhatsApp message
- Customer opt-out
- Out-of-stock product in active campaign
- Interrupted video rendering
- Marketplace synchronisation conflict

Use representative test data.

Do not modify live inventory during testing.

## 144. Observability

Implement:

- Structured logs
- Correlation identifiers
- Application metrics
- Worker metrics
- Job queue metrics
- Database monitoring
- Error tracking
- Integration health
- Storage monitoring
- GPU monitoring
- Security event monitoring
- Alerting

Avoid logging secrets or unnecessary personal data.

## 145. Backup and disaster recovery

Implement:

- Database backups
- Object storage backups or versioning
- Configuration backups
- Restore procedures
- Backup verification
- Recovery testing
- Documented recovery objectives
- Tenant-level export where feasible
- Incident response procedures

Do not claim backups are reliable without testing restoration.

## 146. Deployment

Support:

- Local development
- Docker-based development
- Test environment
- Staging environment
- Production environment
- Local AI worker deployment
- Hosted AI worker deployment

Provide:

- Environment templates
- Secret configuration
- Database migration commands
- Build scripts
- Health checks
- CI/CD pipelines
- Rollback instructions
- Windows-compatible local setup

Keep development, staging and production credentials separate.

---

# PART J — IMPLEMENTATION ROADMAP

## 147. Phase 0 — Discovery and foundation

Deliver:

- Repository analysis
- Architecture
- Technology decisions
- Database design
- Design system
- Security model
- Multi-tenancy
- Authentication
- Tenant onboarding
- Feature tracker
- Baseline tests

## 148. Phase 1 — Minimum viable retail digitisation

Deliver:

- Product master
- Mobile photography
- Barcode scanning
- SKU lookup
- Price entry
- Quantity verification
- Draft creation
- Employee assignments
- Basic inventory
- Product review
- Basic publishing
- Abhixo integration contract

This phase must provide immediate business value without advanced AI.

## 149. Phase 2 — Local AI processing

Deliver:

- Local worker
- Background removal
- Image enhancement
- Quality validation
- OCR
- Product recognition
- Description generation
- Category suggestions
- Asynchronous processing
- AI health dashboard

## 150. Phase 3 — Supplier imports and operational scale

Deliver:

- PDF import
- Excel import
- CSV import
- ZIP import
- Image import
- Supplier mapping
- Image permission management
- Duplicate detection
- Variant management
- Physical store mapping
- Bulk review
- Inventory reconciliation

## 151. Phase 4 — WhatsApp and digital catalogues

Deliver:

- Manual WhatsApp sharing
- Product links
- PDF catalogues
- Web catalogues
- QR catalogues
- Product enquiry links
- Catalogue templates
- Official integration framework
- Customer consent foundation

This phase must be useful without paid WhatsApp APIs.

## 152. Phase 5 — Graphic design and marketing content

Deliver:

- Brand Studio
- Design editor
- Poster generation
- Product image templates
- Social content generation
- Festival templates
- Campaign planner
- Content calendar

## 153. Phase 6 — Video Studio

Deliver:

- Video templates
- Storyboards
- Product slideshows
- Captions
- Voice-over
- Rendering engine
- Video export
- Social media formats

## 154. Phase 7 — Storefront and customer commerce

Deliver:

- Storefront builder
- Product pages
- Cart
- Checkout
- Order management
- Payment integration
- CRM
- Customer segmentation
- Loyalty
- Customer enquiries

## 155. Phase 8 — Social and marketplace integrations

Deliver:

- Official social account connections
- Supported scheduling
- Supported publication
- Marketplace adapter framework
- Channel-specific validation
- Product synchronisation
- Inventory synchronisation
- Order import
- Integration health

Implement integrations individually.

Mark those requiring external approval or credentials as blocked or unverified.

## 156. Phase 9 — Advertising and intelligence

Deliver:

- Advertising creative generation
- Campaign planning
- Advertising budget approval
- Inventory intelligence
- AI business advisor
- AI marketing manager
- Business analytics
- Forecasting

## 157. Phase 10 — Automation and SaaS monetisation

Deliver:

- Workflow automation
- Subscription plans
- Entitlements
- Usage metering
- Billing
- Tenant administration
- Support centre
- Cost controls
- Internationalisation

Design entitlement boundaries from the beginning even if commercial billing is activated later.

## 158. Phase 11 — Advanced productivity

Deliver:

- Voice-based cataloguing
- Multi-product photography
- Video frame extraction
- Intelligent product prioritisation
- Advanced forecasting
- Advanced visual search
- Supplier self-service

These features must not delay earlier commercial releases.

## 159. Phase 12 — Production hardening

Deliver:

- Security review
- Tenant isolation testing
- Performance testing
- Backup and recovery testing
- Accessibility review
- Deployment
- Employee training
- Operational documentation
- Pilot execution
- Production readiness assessment

---

# PART K — BUSINESS EXECUTION AND GO-TO-MARKET

## 160. Abhis Corner pilot

Use Abhis Corner as the first pilot tenant.

Initial objectives:

- Establish a permanent photography station.
- Recruit one or two cataloguing assistants.
- Request authorised supplier catalogues.
- Map physical store locations.
- Catalogue 200–300 pilot products.
- Measure actual throughput.
- Prepare the first 500 products.
- Launch the first Abhixo collection.
- Generate WhatsApp catalogues.
- Generate initial marketing posters.
- Generate initial product reels.
- Measure customer enquiries and sales.

Do not wait for the complete 15,000-product catalogue.

## 161. Photography station operational guide

Generate a practical guide covering:

- Lightbox
- Smartphone stand
- LED lighting
- Barcode scanner
- Background material
- Product placement
- Photography angles
- Reflective product handling
- Transparent product handling
- Price verification
- Stock verification
- Product return to shelf
- Daily cleanup
- Equipment maintenance

Provide editable equipment budget estimates.

Do not assume expensive photography equipment is necessary.

## 162. Retailer onboarding playbook

Create a repeatable implementation playbook for future customers.

Include:

- Business assessment
- Inventory assessment
- Existing catalogue import
- Photography station setup
- Employee training
- AI worker installation
- Pilot
- Catalogue launch
- WhatsApp launch
- Storefront launch
- Marketing campaign launch
- Performance review

## 163. Commercial validation

Track:

- Time to first product
- Time to first catalogue
- Time to first WhatsApp share
- Time to first storefront launch
- Time saved per product
- Cost per approved product
- Weekly active retailers
- Trial activation
- Free-to-paid conversion
- Customer retention
- Subscription revenue
- Infrastructure cost
- Support cost
- Gross margin

Do not present revenue projections as guaranteed outcomes.

Validate pricing with actual retailer feedback.

## 164. Product-led growth

Evaluate:

- Free catalogue generator
- Free product photography tools
- Free QR catalogue
- Free WhatsApp sharing
- Free mini storefront
- Referral programme
- Retailer case studies
- Supplier partnerships
- Retail associations
- Agency partnerships
- Local onboarding services

Use free capabilities to demonstrate value without making the free plan economically unsustainable.

---

# PART L — DOCUMENTATION AND EXECUTION GOVERNANCE

## 165. Mandatory repository documentation

Create and maintain:

- CLAUDE.md
- PRODUCT_MASTER_SPECIFICATION.md
- MASTER_IMPLEMENTATION_TRACKER.md
- FEATURE_STATUS_MATRIX.md
- ARCHITECTURE.md
- ARCHITECTURAL_DECISIONS.md
- DATABASE_DESIGN.md
- API_DOCUMENTATION.md
- MULTI_TENANCY_DESIGN.md
- SECURITY_ARCHITECTURE.md
- LOCAL_AI_SETUP_GUIDE.md
- AI_MODEL_LICENSE_REGISTER.md
- AI_BENCHMARK_REPORT.md
- AI_COST_MANAGEMENT.md
- PHOTOGRAPHY_STATION_SOP.md
- EMPLOYEE_TRAINING_GUIDE.md
- SUPPLIER_IMPORT_GUIDE.md
- WHATSAPP_INTEGRATION_GUIDE.md
- DESIGN_STUDIO_GUIDE.md
- VIDEO_STUDIO_GUIDE.md
- STOREFRONT_GUIDE.md
- MARKETPLACE_INTEGRATION_GUIDE.md
- ABHIXO_INTEGRATION_GUIDE.md
- OWNER_OPERATIONS_GUIDE.md
- SUBSCRIPTION_BILLING_GUIDE.md
- AUTOMATION_GUIDE.md
- TESTING_STRATEGY.md
- TESTING_REPORT.md
- PILOT_EXECUTION_PLAN.md
- COST_AND_CAPACITY_PLAN.md
- DEPLOYMENT_GUIDE.md
- BACKUP_AND_RECOVERY_GUIDE.md
- SECURITY_REVIEW.md
- COMPLIANCE_READINESS.md
- KNOWN_LIMITATIONS.md
- GO_TO_MARKET_PLAN.md

Follow existing repository conventions if applicable.

## 166. Persistent feature tracker

Assign a unique requirement identifier to every major feature.

Maintain:

- Requirement ID
- Studio
- Feature
- Description
- Priority
- Dependencies
- Implementation phase
- Frontend status
- Backend status
- Database status
- Security status
- Testing status
- Integration status
- Documentation status
- Known issues
- Completion evidence

Allowed statuses:

- Not started
- In progress
- Implemented
- Tested
- Verified
- Blocked
- Deferred

Do not mark a feature verified without evidence.

## 167. Original AI Catalog Studio requirements traceability

Create a dedicated traceability matrix ensuring that all original 52 sections of Abhixo AI Catalog Studio remain covered.

The matrix must explicitly include:

1. Development role.
2. Business background.
3. Business objectives.
4. Existing application analysis.
5. Cost and infrastructure.
6. Architecture.
7. Catalog dashboard.
8. Mobile photography.
9. Express cataloguing.
10. Voice cataloguing.
11. Image processing.
12. Photography quality.
13. Product recognition.
14. Barcode recognition.
15. OCR.
16. Product descriptions.
17. Category management.
18. Variants.
19. Duplicate detection.
20. Supplier management.
21. Supplier imports.
22. Image rights.
23. Multi-product photography and video.
24. Inventory integration.
25. Physical store mapping.
26. Pricing.
27. Employee work management.
28. Owner command centre.
29. Verification workflow.
30. Bulk review.
31. Bulk publishing.
32. Incremental launch.
33. Budget and workforce calculator.
34. AI job orchestration.
35. Local AI worker.
36. Asset storage.
37. Database design.
38. UI/UX.
39. Security and privacy.
40. Indian e-commerce readiness.
41. Reporting.
42. Notifications.
43. Testing.
44. Performance.
45. Implementation phases.
46. Three-day pilot.
47. Employee training.
48. Permanent new-stock workflow.
49. Future capabilities.
50. Definition of done.
51. Documentation.
52. Execution instructions.

Map every original section to the expanded requirement IDs, implementation files, tests and verification evidence.

Do not omit original functionality because the product scope has expanded.

## 168. Future extension points

Design extension points for:

- Multiple retail chains
- Dedicated enterprise deployments
- Additional marketplaces
- Additional countries
- Additional tax regimes
- POS integrations
- Accounting integrations
- Supplier portals
- Customer visual search
- Product recommendations
- Multilingual search
- Distributor networks
- Wholesale commerce
- White-label SaaS
- Agency management
- Developer APIs
- Integration marketplace

Do not allow speculative future features to delay the initial product.

## 169. Definition of done

A feature is complete only when:

- Frontend works.
- Backend works.
- Database persistence works.
- Tenant isolation works.
- Authorisation works.
- Input validation works.
- Error handling works.
- Loading and empty states work.
- Relevant tests pass.
- Documentation exists.
- Existing functionality remains operational.
- No fake data is presented as production data.
- No placeholder buttons are represented as complete.
- No unsupported integration is represented as verified.
- No paid dependency has been silently introduced.
- Acceptance criteria have been demonstrated.

## 170. Claude Code development discipline

Maintain continuity across sessions.

At the beginning of every development session:

1. Read CLAUDE.md.
2. Read the master implementation tracker.
3. Review architectural decisions.
4. Inspect current repository status.
5. Identify unfinished work.
6. Identify the next highest-priority task.
7. Review relevant tests.

During development:

- Make incremental changes.
- Reuse existing components.
- Avoid unnecessary rewrites.
- Keep business logic separate from presentation.
- Follow coding standards.
- Validate assumptions.
- Maintain test coverage.
- Update documentation.
- Avoid exposing credentials.
- Preserve backward compatibility.

At the end of each session:

- Run relevant tests.
- Fix discovered defects.
- Update feature status.
- Record changed files.
- Record migration requirements.
- Record remaining work.
- Record blockers.
- Record the next recommended task.

Do not repeatedly regenerate the entire application.

## 171. Autonomous decision-making boundaries

Make reasonable technical decisions autonomously.

Ask for clarification only when decisions materially affect:

- Business operations
- Financial expenditure
- Security
- Legal compliance
- Production data
- External publication
- Advertising activation
- Customer communication
- Destructive migrations
- Commercial licensing

Document decisions made without explicit owner guidance.

## 172. Final execution instructions

Do not respond with only a conceptual architecture or development recommendations.

Start by creating or inspecting the actual Retailviya repository.

Then:

1. Establish the architecture.
2. Create the master specification file.
3. Create CLAUDE.md.
4. Create the persistent implementation tracker.
5. Create the original 52-section traceability matrix.
6. Establish multi-tenant foundations.
7. Implement authentication and tenant onboarding.
8. Implement the first usable product catalogue.
9. Implement mobile photography.
10. Implement barcode scanning.
11. Implement product drafts.
12. Implement price and stock verification.
13. Implement review and approval.
14. Implement basic catalogue publication.
15. Prepare the Abhis Corner pilot.
16. Implement subsequent phases incrementally.

Do not attempt to build all 20 studios superficially in a single development pass.

Prioritise working vertical slices.

The first major business milestone is:

**An employee can photograph a physical product, scan or assign its SKU, verify price and stock, submit it for approval, and make the verified product available through a digital catalogue or Abhixo.**

The second major milestone is:

**A retailer can select verified products and automatically generate a professional WhatsApp-shareable catalogue, promotional poster and product links.**

The third major milestone is:

**A retailer can create a complete marketing campaign using existing product data without requiring a separate photography, graphic design or marketing agency.**

The ultimate outcome is a production-ready, commercially viable, multi-tenant AI-powered retail operating system.

The primary measure of success is not the number of features, screens, AI models or lines of code.

The primary measure of success is how quickly, accurately and economically a traditional retailer can digitise products, reach customers, generate sales and grow the business.

**Begin implementation now.**
