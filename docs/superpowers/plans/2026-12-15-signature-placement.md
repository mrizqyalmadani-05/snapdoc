# Signature Placement Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let the user drag and resize the scanned signature anywhere on the page, persisted per page and applied on every re-render/export.

**Architecture:** A normalized `SignaturePlacement` (left/top/width fractions) is stored as a small text sidecar next to the signature PNG, so Room needs no migration. `ImageProcessor.render` reads the placement and draws the signature after crop/rotate/filter, clamped inside the page. A full-screen Compose dialog edits the placement with drag + pinch.

**Tech Stack:** Kotlin, Compose Material 3, Hilt, Room (unchanged), JUnit4.

**Spec:** `docs/superpowers/specs/2026-12-15-signature-placement-design.md`

## Global Constraints

- Coordinates are fractions 0..1 of the **final** page, never pixels.
- No Room schema change; documents from v1.1 must render exactly as before when no placement file exists.
- No new dependencies, no new permissions.
- All UI strings in both `values/strings.xml` and `values-in/strings.xml` (parity enforced).
- minSdk 24, targetSdk 36, Compose BOM unchanged.

## Review Focus

- A placement file that is corrupt or out of range must never push the signature off-page or crash the renderer.
- Cancelling the position dialog must leave the page byte-identical (no re-render).
- Removing the signature must also remove its placement file, or the next signature would inherit a stale position.
- Re-cropping a page must keep the signature visible and inside the new page bounds.

---

### Task 1: Placement model + clamped layout math

**Files:**
- Modify: `app/src/main/java/com/rizqy/docscanner/domain/util/SignatureLayout.kt`
- Test: `app/src/test/java/com/rizqy/docscanner/domain/util/SignatureLayoutTest.kt`

**Interfaces:**
- Produces:
  - `data class SignaturePlacement(leftFraction: Float, topFraction: Float, widthFraction: Float)` with `fun toStorage(): String` and `companion object { fun fromStorage(value: String?): SignaturePlacement? }`
  - `SignatureLayout.defaultBounds(pageWidth, pageHeight, signatureWidth, signatureHeight): SignatureBounds` (renamed from today's `bounds`)
  - `SignatureLayout.bounds(placement: SignaturePlacement, pageWidth: Int, pageHeight: Int, signatureWidth: Int, signatureHeight: Int): SignatureBounds`
  - Constants `MIN_WIDTH_FRACTION = 0.10f`, `MAX_WIDTH_FRACTION = 0.80f`, `MAX_HEIGHT_FRACTION = 0.40f`

- [ ] **Step 1: Write failing tests** for round-trip (`"0.6,0.78,0.36"`), garbage input returning null, centering a placement, and clamping a placement at `left=0.95` so `left + width <= pageWidth`, plus a tall signature capped at 40% page height.
- [ ] **Step 2: Run** `:app:testDebugUnitTest` — fails to compile (missing API).
- [ ] **Step 3: Implement** the data class, storage format, and clamped bounds. Keep the old bottom-right math as `defaultBounds`.
- [ ] **Step 4: Run tests** — 4 new tests pass.

### Task 2: Persist placement in app storage

**Files:**
- Modify: `app/src/main/java/com/rizqy/docscanner/data/file/FileStorageManager.kt`

**Interfaces:**
- Produces: `signaturePlacementFile(documentId, pageId): File`, `readSignaturePlacement(documentId, pageId): SignaturePlacement?`, `writeSignaturePlacement(documentId, pageId, placement)`, `deleteSignatureFiles(documentId, pageId)`.

- [ ] **Step 1: Implement** the four helpers (write via temp-then-rename, read with `runCatching`).
- [ ] **Step 2: Compile check** with `:app:compileDebugKotlin`.

### Task 3: Render with placement

**Files:**
- Modify: `app/src/main/java/com/rizqy/docscanner/data/image/ImageProcessor.kt`
- Modify: `app/src/main/java/com/rizqy/docscanner/domain/usecase/RenderPageUseCase.kt`

**Interfaces:**
- Consumes: `SignaturePlacement`, `SignatureLayout.bounds(placement, ...)`, `FileStorageManager.readSignaturePlacement`.
- Produces: `ImageProcessor.render(..., signature: File?, placement: SignaturePlacement? = null)`.

- [ ] **Step 1: Implement** — `stampSignature` takes the optional placement and falls back to `defaultBounds` when null.
- [ ] **Step 2: Wire** `RenderPageUseCase` to read and pass the placement.
- [ ] **Step 3: Compile check.**

### Task 4: Move-signature use case + cleanup

**Files:**
- Create: `app/src/main/java/com/rizqy/docscanner/domain/usecase/MovePageSignatureUseCase.kt`
- Modify: `app/src/main/java/com/rizqy/docscanner/domain/usecase/RemovePageSignatureUseCase.kt`
- Modify: `app/src/main/java/com/rizqy/docscanner/domain/usecase/CreatePageUseCase.kt`
- Modify: `app/src/main/java/com/rizqy/docscanner/data/repository/DocumentRepositoryImpl.kt`

**Interfaces:**
- Produces: `MovePageSignatureUseCase.invoke(page: DocumentPage, placement: SignaturePlacement): DocumentPage` — writes the sidecar, re-renders, persists the page.

- [ ] **Step 1: Implement** the use case (same shape as `SignPageUseCase`).
- [ ] **Step 2: Delete the sidecar** in `RemovePageSignatureUseCase`, in `CreatePageUseCase` when replacing a page, and in `DocumentRepositoryImpl.deletePage`.
- [ ] **Step 3: Compile check.**

### Task 5: Position dialog + editor wiring + strings

**Files:**
- Create: `app/src/main/java/com/rizqy/docscanner/presentation/components/SignaturePlacementDialog.kt`
- Modify: `app/src/main/java/com/rizqy/docscanner/presentation/editor/EditorViewModel.kt`
- Modify: `app/src/main/java/com/rizqy/docscanner/presentation/editor/EditorScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-in/strings.xml`

**Interfaces:**
- Consumes: `MovePageSignatureUseCase`, `FileStorageManager`, `ImageProcessor`.
- Produces: `EditorViewModel.moveSignature(pageIndex: Int, placement: SignaturePlacement)`, `suspend fun loadUnsignedPreview(page: DocumentPage): Bitmap?`, `suspend fun loadSignature(page: DocumentPage): Bitmap?`.
- Dialog: `SignaturePlacementDialog(pageBitmap, signatureBitmap, initial: SignaturePlacement, onDismiss, onSave: (SignaturePlacement) -> Unit)`.

- [ ] **Step 1: Implement the dialog** — aspect-fit page, drag with one finger, pinch with two, live fraction clamping, Reset/Cancel/Save buttons.
- [ ] **Step 2: Wire the editor** — "Atur posisi" button next to "Hapus tanda tangan"; dialog seeds from the stored placement or from `defaultBounds` when absent.
- [ ] **Step 3: Add 5 strings** in EN and ID (`editor_move_signature`, `signature_position_title`, `signature_position_hint`, `signature_position_reset`, `signature_position_save`).
- [ ] **Step 4: Compile + lint.**

### Task 6: Build and verify

- [ ] `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug`
- [ ] Bump `versionCode = 3`, `versionName = "1.2.0"`, `:app:assembleRelease`, copy to `dist/DocScanner-1.2.0.apk`, `apksigner verify`.
- [ ] Update README feature list.
