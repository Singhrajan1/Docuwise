# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Students and working professionals who accumulate a large volume of PDFs and documents on their personal Android phone. They use a single device for mixed personal and academic documents: payslips, invoices, tax forms, travel tickets, hall tickets, exam papers, lab manuals, contracts, prescriptions, and identity documents. They do not want to manually sort files into folders, maintain cloud accounts for private documents, or lose track of which version of a file is current.

Secondary audience: anyone who receives large numbers of PDFs through WhatsApp, email, or downloads and finds their Downloads folder unmanageable.

## Product Purpose

DocuWise is a 100% offline, on-device document intelligence app for Android. It automatically scans the device storage for PDFs, classifies them into six categories (Finance, Legal, Academics, Personal, Books, General), detects duplicates, tracks file revisions across time, and enables semantic search across all documents — without any document ever leaving the device or requiring a network connection.

Success means: a user can open the app and immediately find any document they are looking for, understand what has changed in their files, and reclaim storage from duplicates — all with zero setup and zero cloud dependency.

## Positioning

Every feature runs 100% offline, on-device, with no cloud sync, no AI API calls, and no account required. The semantic search engine, duplicate detection (MinHash), document summarizer, category classifier, and TF-IDF search index all run locally in Kotlin. No competing document manager offers this combination of AI-grade organization with absolute privacy.

## Operating Context

- Users scan their Downloads, WhatsApp Documents, and internal storage once (via foreground service) and then browse results in the app.
- Documents arrive through WhatsApp shares, email downloads, browser downloads, and institutional portals (university, bank, employer).
- The primary use situation is "I need to find that document right now" — low patience, high intent.
- Secondary use: periodic cleanup — reviewing duplicates, moving items to bin, checking what has been revised.
- Device: primarily mid-range Android phones (Xiaomi/MIUI confirmed test device), single-handed use common.
- No tablet UI currently targeted.

## Capabilities and Constraints

- **Six fixed document categories:** Finance, Legal, Academics, Personal, Books, General — no new categories will be added.
- **100% offline:** no network calls, no cloud sync, no remote AI, no TFLite/ONNX models.
- **Semantic search:** TF-IDF index with English stemmer, synonym expansion, fuzzy typo tolerance (edit-distance-1), category inference boost, and user "Not Relevant" feedback loop stored in Room DB.
- **Duplicate detection:** MinHash similarity engine; clusters shown in Duplicates tab with MB reclaimable.
- **Revision tracking:** detects when a scanned file has been modified since last scan; shows revision history modal.
- **Recycle bin:** 15-day auto-purge via WorkManager; documents moved to bin are removed from all active views.
- **Document viewer:** PDF page rendering via PdfBox; QuickLook modal; Vertical Split Diff Viewer for side-by-side comparison.
- **Extractive summaries:** on-device text extraction from PDF; no generative AI.
- **Navigation:** WhatsApp-style bottom navigation bar with 5 tabs (Overview, Duplicates, Bin, AI Hub, possibly Settings).
- **minSdk 26 (Android 8), targetSdk 35 (Android 15).**
- **Language:** Kotlin + Jetpack Compose + Material 3.

## Brand Commitments

None locked. The current visual identity — Emerald green (`EmeraldDark`, approx. `#1B5E20`) as the primary accent, Material 3 baseline components, dark-capable theming — is incumbent but open to redesign. The name **DocuWise** is confirmed.

## Evidence on Hand

- Full working Android app installed on Xiaomi/MIUI device (`VORCWSQSOVZHFUWW`).
- Source code at `/Users/piyushagarwal/Projects/DocuWise`.
- Screens implemented: OverviewScreen, DuplicatesScreen, BinScreen, AiAssistantScreen, PermissionRationaleScreen.
- Components: QuickLookModal, VerticalSplitDiffViewer, AiSummaryModal, RevisionHistoryModal.
- No design mocks, brand kit, logo file, or user research data exists yet.

## Product Principles

1. **Privacy is the product.** Every capability — search, categorization, duplicate detection, summarization — must run entirely on-device. No exception for convenience.
2. **Zero setup, immediate value.** The user installs, grants storage permission, scans once, and the app is useful. No accounts, no onboarding walls, no manual folder configuration.
3. **Intent over friction.** Search and navigation are optimized for the "find it now" moment. Relevance ranks by genuine document match, not arbitrary metadata.
4. **Honest intelligence.** AI features (search, classification, summaries) surface their confidence; they never fabricate content, invent summaries, or claim capabilities beyond what on-device processing can deliver.
5. **Own the device, respect the user.** The app works with the file system the user already has — it does not demand a proprietary format, lock-in, or reorganization of their existing folder structure.

## Accessibility & Inclusion

- Material 3 color roles required (not raw hex) so light/dark and system contrast modes work automatically.
- Touch targets minimum 48×48 dp per Android platform requirement.
- Font sizes in `sp` units to respect system font scale.
- No specific WCAG level formally required yet; standard Material 3 accessibility is the current floor.
