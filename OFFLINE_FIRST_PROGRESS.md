# Offline-first implementation progress

Working repository: https://github.com/loay94an/Screen-translation

## Current objective

Make the primary screen-translation path local-first and prevent a selected local engine from silently sending text to a remote provider.

## Progress

| Stage | Status | Evidence / next action |
|---|---|---|
| 1. Initial repository diagnosis | Complete (first pass) | 1,341 tracked tree entries; Android app, MediaProjection, OCR, overlay, translation routing, model catalog and local GGUF runtime are present. Continue reviewing runtime integration and tests. |
| 2. Offline translation foundation | In progress | New installs default to the device language and LOCAL_HY_MT2; local routes no longer silently fall back to OpenAI. Existing GGUF import is retained. Fixed the storage-policy call to use the catalog's actual nested policy object, and added a per-chunk free-space guard so imports also retain a 128 MiB reserve when the document provider does not report file size. CI verification is pending: the earlier CI and Kotlin/Java CodeQL jobs were cancelled before producing a result. A later test-source review found a missing `assertFalse` import, which has been fixed in commit 7592249; the progress log formatting was fixed in b2947fa. The two fixes still need a fresh successful CI run. |
| 3. Automatic capture / incremental OCR | Not started | Review capture service lifecycle, frame deduplication, OCR stability and translation scheduling. |
| 4. Overlay placement and RTL | Not started | Verify translated bounding boxes, Arabic shaping, RTL direction, multiline sizing and collision behavior. |
| 5. Images, games, video and speech | Not started | Separate what is technically supported from DRM / FLAG_SECURE / Android capture restrictions; keep speech models local. |
| 6. Arabic-first setup and model management | Not started | Verify onboarding, language selection, local model import, integrity checks, persistent storage and offline readiness state. |
| 7. Device and airplane-mode validation | Not started | Requires a real APK/device test on TECNO CK7n; do not claim success before that test. |

## Confirmed issues from the first pass

6. `LocalModelCatalogPolicyTest` called `assertFalse` without importing it. Added the missing JUnit import in commit `759224925cb244733eb8f079d9dea5afa12e214e`. The earlier CI run was cancelled before the fix and cannot validate it.

1. Settings originally defaulted to TranslatorEngine.OPENAI and target language zh-CN. New installs now use LOCAL_HY_MT2 and the device's current language code.
2. RoutingTranslator.engineFor() previously returned the OpenAI translator when several local routes were unsupported or the local native runtime was unavailable. These local branches now return an explicit offline-unavailable translator that raises a clear error instead of silently using a network provider.
3. ML Kit Translate calls downloadModelIfNeeded() and is therefore not a guaranteed first-install offline engine. It must only be considered ready after its required language models are present on-device.
4. The local Hy-MT2 GGUF preset is approximately 1.13 GB and is not embedded in the current source snapshot. A user must download it once or import a compatible model file before local translation can run. This is not yet a zero-download first-launch experience.
5. The app's Gradle pre-build task fetches ONNX Runtime / sherpa archives if they are not cached. This affects offline builds, not necessarily runtime operation after installation, and must be handled separately from the app's offline runtime guarantee.
6. A persistent GGUF catalog, local import UI, cancellation, metadata validation, and per-model settings already exist upstream; these were retained rather than duplicated. The new storage preflight prevents beginning a known-size import when the model plus a 128 MiB reserve cannot fit.

## Offline acceptance rules

- A local engine selection must never silently switch to OpenAI, Anthropic, Google, DeepL or another remote provider.
- A missing model must produce a clear local-model readiness message, not a cloud request.
- Runtime OCR, translation, and overlay must be tested with airplane mode enabled after all required local models have been installed/imported.
- Model downloads/imports must be explicit, integrity-checked, persisted across app restarts, and never required again after a successful install.
- Do not label the app fully offline until the above runtime test passes on the target device.

## Latest implementation branch

offline-first-foundation

The branch contains offline-routing/defaults changes and safer GGUF import storage handling. CI/build and device verification are still pending.
