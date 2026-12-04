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


## Mandatory first-install requirement (user decision, 2026-12-03)

The acceptance target is now stricter than ordinary offline-first:

- A clean install must contain every resource required for the advertised offline screen-translation path. No in-app model download, language-pack download, or first-run network setup may be required.
- Bundle the selected translation weights, OCR weights/data, language-identification resources, tokenizer/config/template files, and all native runtime libraries inside the delivered install package(s).
- First launch must initialize and verify bundled resources locally. Any staging/copy into app-private storage must be local file I/O from the installed package, not a network fetch.
- Remove/disable download-only setup paths for resources that are required for the core offline mode. Optional cloud features may remain clearly optional and must never be used as fallback.
- Test from a clean install with networking disabled before declaring readiness.

### Packaging decision and current status

This requirement is **not implemented yet**. The current source still exposes downloadable GGUF presets (Hy-MT2 is approximately 1.13 GB), OCR model download flows, and a Gradle pre-build task that retrieves ONNX Runtime / sherpa artifacts when not cached. The default local-engine setting therefore does not make the installed app self-contained.

The next engineering task is a resource inventory and packaging redesign:
1. Enumerate every model/config/tokenizer/ONNX/native file used by the selected OCR + translation path, including transitive runtime assets.
2. Choose the smallest compatible complete local model set that supports the required language directions. Do not ship multiple overlapping LLMs without a demonstrated need.
3. Vendor/pin all runtime dependencies and model assets in the build inputs, with SHA-256 verification; ensure the final APK/AAB includes them and does not fetch them at first launch.
4. Add an install-time/resource-readiness test that checks every required asset exists and matches its expected digest.
5. Validate package size, install/storage footprint, peak RAM and inference latency on the TECNO CK7n. If the full required resource set cannot fit or run acceptably, the architecture/model choice must be revised rather than asking the user to download files later.

A single APK containing a 1.13 GB translation model plus OCR assets may be very large. Android app-store delivery limits and device storage/RAM must be measured before choosing APK versus split APK/AAB delivery. Split delivery is acceptable only if all required splits are installed automatically as part of the normal app installation; an in-app download is not acceptable.

### Revised completion gates

- Self-contained install package: not started.
- Bundled OCR + language ID assets: inventory not complete.
- Bundled translation model: not packaged; current Hy-MT2 remains download/import based.
- Build-time dependencies vendored/pinned without network fetch: not complete.
- Clean-install airplane-mode test: not run.
- TECNO CK7n RAM/storage/performance validation: not run.


## Resource inventory — first source pass (2026-12-03)

The first recursive Git tree inventory is complete for tracked paths at commit `6a20dc743bc73b09bfcb8dcfb10bc6bfaf7072dc`. It is a source inventory only; it does not prove runtime readiness or successful packaging.

### Tracked app assets

There are exactly 10 tracked files under `app/src/main/assets/`:

| Path | Bytes | Purpose / status |
|---|---:|---|
| `asr/silero_vad.onnx` | 643,854 | Voice activity detection; speech feature, not required for text-only screen translation |
| `models/bubble_detection/detector-v4-s_int8.onnx` | 11,120,765 | Bubble detection / layout enhancement |
| `models/doc_orientation/doc_ori.onnx` | 6,788,069 | Document orientation |
| `models/doc_orientation/textline_ori.onnx` | 1,019,454 | Text-line orientation |
| Remaining 6 files | 361,149 | Licenses / notices; no translation weights or primary OCR detector/recognizer weights

Total tracked app assets: 19,933,291 bytes (about 19.0 MiB). |

No GGUF translation model, PaddleOCR detection/recognition pair, Manga OCR model, or language-pack file is tracked in this assets directory. The exact total of tracked assets is recorded by the Git tree; the two orientation models and bubble model are present, but they do not replace the main OCR recognition models.

### Runtime and model-loading paths confirmed from source

- New installs default to `OcrEngineKind.ML_KIT_AUTO` and `TranslatorEngine.LOCAL_HY_MT2`.
- The app dependencies include bundled ML Kit Text Recognition artifacts for Latin, Japanese, Chinese and Korean, plus ML Kit Language ID. Their final APK contents still need to be verified from an actual build; dependency declarations alone are not package evidence.
- Devanagari OCR uses the Google Play services optional module-install path (`MlKitOcrModuleManager`); this is not suitable as a required first-install offline feature.
- PaddleOCR PP-OCRv5 mobile requires three separately downloaded files (detector ONNX, recognizer ONNX, and recognition dictionary/config YAML). Its installer currently fetches from Hugging Face / hf-mirror.
- Manga OCR has a separate model installer and a model-download path; source comments estimate roughly 140 MB and note that the upstream source may require a proxy.
- Document-orientation ONNX files and bubble detection ONNX are already in app assets. The orientation installer also contains bundled-asset staging logic.
- Hy-MT2 is the selected translation model, but `LlmModelInstaller` currently downloads the GGUF into app-private storage or imports it from a user-provided URI. It does not read a bundled model asset.
- ML Kit Translate is present as an optional dependency and downloads language models on demand; it must not be part of the required offline path.
- The default selected translation route remains dependent on the Hy-MT2 GGUF file being installed. The app's current settings default therefore still leads to a missing-model state on a clean install.

### Build-time dependencies versus installed runtime assets

- `:app:preBuild` depends on `prepareOnnxRuntime`, which downloads pinned sherpa-onnx and ONNX Runtime archives when their generated build outputs are absent or fail SHA-256 validation. The two archive SHA-256 values are hard-coded in `app/build.gradle.kts`. This is a build-time network dependency, not proof of a runtime download.
- The ONNX task extracts Java bindings and arm64 JNI libraries into generated build outputs. They are wired into `jniLibs` and file dependencies, but no generated output is committed in the repository.
- `:llama-android` builds JNI/native libraries from the `third_party/llama.cpp` Git submodule. The submodule source is not a prebuilt runtime asset in `app/src/main/assets`; its exact pinned gitlink and CI checkout behavior still need separate validation.
- Gradle plugin and Maven dependency resolution also needs a clean-cache/offline-build assessment. This is distinct from the app's no-network-after-install requirement.

### Inventory conclusion and next implementation decision

The current project cannot meet the self-contained install requirement by simply changing a default setting. The core gaps are the missing Hy-MT2 GGUF weights and the unverified final packaging of the OCR/runtime dependencies. The selected core path should be narrowed to one OCR configuration and one translation model; optional OCR, speech, cloud and ML Kit Translate download paths must not block or silently participate in the core flow.

No model has been silently substituted. Hy-MT2 remains the intended translation candidate until its package size, license, supported language coverage, native compatibility and actual TECNO CK7n memory/latency are validated. The current 1.13 GB estimate makes packaging and device tests mandatory before the model choice is final.

### CI status observed during this inventory

For commit `6a20dc743bc73b09bfcb8dcfb10bc6bfaf7072dc`, GitHub reported:
- CI run `47161381725`: `in_progress`
- CodeQL run `47161381614`: `in_progress`

These are running checks, not passing checks. Their final conclusions must be checked before marking the source foundation verified.

### Next concrete tasks

1. Finish a complete dependency/model inventory, including exact upstream revisions, file sizes and SHA-256 hashes for the chosen OCR + translation assets.
2. Verify which ML Kit artifacts truly bundle their model weights and inspect the resulting APK/AAB contents rather than inferring from Maven coordinates.
3. Decide a supported delivery format for the required large translation weights (single APK versus automatically installed install-time asset split); no post-install download is allowed.
4. Implement build-time acquisition with pinned immutable revisions and SHA-256 validation, then package every required asset and add a test that fails if any required asset is absent.
5. Remove required first-run model download/import steps from the core flow while preserving optional features as explicitly optional.
6. Run clean build, inspect APK/AAB contents and sizes, then clean-install with airplane mode and test on TECNO CK7n.


## Official ML Kit packaging verification (2026-12-03)

Checked Google's Android installation documentation against the exact dependency coordinates in `app/build.gradle.kts`:

- `com.google.mlkit:text-recognition`, `text-recognition-japanese`, `text-recognition-chinese`, and `text-recognition-korean` are the **bundled** ML Kit variants. Their models are statically linked at build time; they do not need a first-run Play Services model download.
- `com.google.mlkit:language-id:17.0.6` is also the bundled Language ID artifact. Google's guide states that it adds about 900 KB and is available immediately.
- The Devanagari dependency currently used by this app is instead `com.google.android.gms:play-services-mlkit-text-recognition-devanagari`, the **unbundled** Play Services variant. The existing `MlKitOcrModuleManager` explicitly installs it through ModuleInstall; this cannot be a required feature for the no-download core path.
- ML Kit Translate is a dynamically downloaded model API; it must remain outside the mandatory offline translation route. The app's local Hy-MT2 route is the intended core translation path.

This narrows the first-install OCR plan: use the bundled Latin/Japanese/Chinese/Korean recognizers and bundled language identification as the baseline; keep Devanagari, ML Kit Translate, Paddle model downloads, Manga OCR downloads, speech downloads and cloud providers as optional features or remove them from the core onboarding. The final APK still needs inspection to prove that the resolved bundled AAR contents were actually packaged.

Official documentation checked:
- https://developers.google.com/ml-kit/vision/text-recognition/v2/android
- https://developers.google.com/ml-kit/language/identification/android
- https://developers.google.com/ml-kit/tips/installation-paths


## Critical translation-model compatibility finding (2026-12-03)

The official Tencent Hy-MT2-1.8B-GGUF model card explicitly states that this GGUF requires the STQ kernel. It lists the Q4_K_M variant at approximately 1.13 GB, declares Apache-2.0, and lists Arabic among its supported languages. This is relevant to the exact model selected by `LlmModelKind.HY_MT2_1_8B_Q4_K_M`.

The repository's pinned `third_party/llama.cpp` gitlink is `620d2225cc436ab0b001e3200e590e3b286ef9ab` (llama.cpp 0.7.0, 2026-10-15). I fetched the pinned `ggml/include/ggml.h` and `ggml/src/ggml.c` at that exact commit: neither contains `GGML_TYPE_STQ1_0` / `STQ1_0`. Therefore the current native runtime does not recognize the model's required tensor type. The existing comment that selecting Q4_K_M avoids the unsupported low-bit kernel is not sufficient evidence of compatibility and conflicts with the official model card.

The candidate upstream implementation is llama.cpp PR #22836:
- https://github.com/ggml-org/llama.cpp/pull/22836
- State observed: open, not merged, `mergeable=false`.
- Head commit: `1e411d8f5a1e23525fa3265dfb4bd76265465397`.
- Compared with the repository's pinned submodule, the PR head is only 3 commits ahead of its old merge base and 1,334 commits behind the current pinned llama.cpp commit.
- The PR's returned workflow runs reported failures (including CPU CI and several ancillary checks). It is not safe to replace the submodule with this stale PR head as-is.

### Impact

The new-install default currently selects `LOCAL_HY_MT2`, but a clean install also lacks the GGUF file and the current pinned native runtime lacks the STQ tensor type. The local route now correctly refuses to fall back to cloud, but the selected model cannot be considered runnable. This is a blocker in Stage 2, not merely a packaging-size concern.

### Required decision before model packaging

Do not download or embed the 1.13 GB Hy-MT2 file into an APK until native compatibility is resolved. The next step is to compare two safe engineering paths:

1. Rebase and review the STQ implementation against the current llama.cpp pin, build the arm64 JNI libraries, and run a real Hy-MT2 GGUF load + inference test; only then consider bundling it.
2. Evaluate an already-supported standard GGUF model (the repository currently has a Qwen3-0.6B Q8_0 preset, estimated at 639 MB) as a smaller fallback candidate. It is a general model rather than a translation-specialized model, so translation quality—especially to Arabic—must be measured before changing the default.

No model default has been changed and no unverified native patch has been adopted. The exact model and runtime must pass a real inference test before packaging.


## Standard-GGUF translation candidate: Tencent HY-MT1.5-1.8B (2026-12-03)

A better native-runtime candidate was found for the next compatibility test:

- Official repository: `tencent/HY-MT1.5-1.8B-GGUF`.
- Exact immutable model revision: `0d49e6cb9e01f6c0896186fc3c6f261cac94f9dd`.
- File: `HY-MT1.5-1.8B-Q4_K_M.gguf`.
- Published size: 1.13 GB.
- Published SHA-256: `4383ac0c3c8e476de98ff979c2a3f069f8c4fb385e7860cf2d28da896cc477c7`.
- Official Tencent model card provides direct `llama.cpp` commands for this Q4_K_M model and its translation prompt templates, and lists Arabic among 36 supported languages.
- The pinned llama.cpp 0.7.0 source includes `LLM_ARCH_HUNYUAN_DENSE` model loading support. This removes the known STQ tensor-type blocker, but a real model-load and inference test is still required.

Official model source: https://huggingface.co/tencent/HY-MT1.5-1.8B-GGUF/tree/0d49e6cb9e01f6c0896186fc3c6f261cac94f9dd

### License and distribution gate

HY-MT1.5 is **not Apache-2.0**. It is governed by the Tencent HY Community License Agreement. The official license file is pinned at:
https://huggingface.co/tencent/HY-MT1.5-1.8B/blob/81fc450c04989f66d8d73c1d3fd72c86fba3fbac/License.txt

Important obligations include:
- Territory excludes the European Union, United Kingdom and South Korea.
- A redistributed app/model must include a copy of the license and the exact required Notice text.
- Distribution and product integration require prominent disclosure of the actual provider's full legal name/entity and an explicit statement that Tencent is not affiliated with or endorsing the product.
- The existing `app/src/main/assets/hy_mt_license.txt` is the old Hy-MT2 Apache notice and is **not** the HY-MT1.5 license or required Notice. It must not be reused as a substitute.

Jordan is not among the named excluded territories, but the full license still applies. Before a public release that bundles HY-MT1.5, the publisher identity/disclosure must be completed and the full license + Notice included. Do not publish this model with a placeholder identity.

### Current decision

HY-MT1.5 Q4_K_M is a promising native-compatible replacement candidate, not yet the selected default. No default was changed and no model binary was downloaded or packaged. Next:
1. Implement an explicit HY-MT1.5 model preset and its official prompt policy (do not label it HY-MT2).
2. Add a compatibility smoke test against the pinned llama.cpp JNI build and run actual inference using the pinned GGUF and SHA-256.
3. Obtain/confirm the publisher identity needed by the license before distributing the model.
4. Design package delivery and storage accounting for the 1.13 GB weights; copying the model out of APK assets may temporarily duplicate its storage footprint.
5. Only after those gates pass, add the pinned build-time asset acquisition and required-asset manifest test.


## HY-MT1.5 candidate integration — source work (2026-12-03)

Implemented a separate HY-MT1.5 path without changing the new-install default:

- Added `HyMt15PromptPolicy` with Tencent's official XX↔XX English prompt and ZH↔XX Chinese prompt. It uses full language names and does not inject the app's page/history wrapper into the model's official segment template.
- Added unit coverage for Arabic target output, Chinese-source/Chinese-target prompt selection, auto source language, regional language tags, and language-name resolution.
- Registered a distinct `HY_MT1_5_1_8B_Q4_K_M` model kind with the immutable Hugging Face revision URL and Q4_K_M metadata. It remains separate from HY-MT2.
- Added `HyMt15Translator`, a separate `LOCAL_HY_MT1_5` translator-engine value, routing, local-model readiness mapping, prompt preview, import filename recognition, and English/Arabic settings labels.
- Added source-wiring and settings model-readiness tests for the new path.

Latest implementation commits:
- `281465d` — HY-MT1.5 official prompt policy
- `072cee1` — prompt language variable-shadowing correction
- `9db45aa` — HY-MT1.5 Q4_K_M model metadata
- `4b144e1` — dedicated HY-MT1.5 translator adapter
- `b2c67aa` — local translator-engine setting
- `2703739` — translator routing
- `1e6b405` — official prompt preview
- `57b5277` — GGUF import filename recognition
- `a51edbd`, `d49b96d`, `78731b9` — settings selection/search labels in English and Arabic
- `0cb6709` — local model readiness mapping
- `7c9b8c5` — readiness tests
- `1687d91` — translator routing/prompt wiring tests

### Validation status and explicit limits

The new source and tests have been committed, but **they are not yet confirmed by a successful CI run**. GitHub Actions has repeatedly cancelled older runs as newer commits arrived; the current run for `1687d919f7c016a79db44d3916a36dd2af402e90` must finish before this integration can be called build-verified.

No HY-MT1.5 GGUF binary has been downloaded, loaded, or run through inference. No native Android inference or TECNO CK7n performance result exists yet. The model is still about 1.13 GB and is not bundled in the APK.

### HY-MT1.5 distribution gate

The HY-MT1.5 license is not the old Hy-MT2 Apache notice. Before redistributing the model inside the self-contained app package, the full HY-MT1.5 license and required Notice must be included, and the required publisher legal-entity disclosure must be supplied. Do not bundle or publish the weights until that gate is resolved. The new model kind is currently a separately downloadable candidate, not a bundled resource.

### Next tasks

1. Let CI/CodeQL complete and repair every compile/test failure introduced by this integration.
2. Confirm the pinned model file's exact size and SHA-256 from the immutable repository revision.
3. Verify the model architecture and tokenizer/chat-template metadata against the pinned llama.cpp runtime, then run actual JNI inference on an arm64 target.
4. Resolve license display/acceptance and publisher disclosure before any public redistribution.
5. Only after successful inference and legal clearance, implement build-time model staging + checksum enforcement + packaged-resource tests. Do not change the default model or claim self-contained installation yet.

## Device-aware model manager implementation (2026-12-03)

- Added `LocalModelDevicePolicy` with Android API, arm64 ABI, available RAM, conservative model-memory estimate, and free-storage checks. It uses a 512 MiB RAM reserve (or 1/16 of total RAM when larger) and a 512 MiB installation reserve.
- Added specialized-first recommendation: a translation-specialized model is preferred only when it passes device checks; otherwise the smallest compatible general model is recommended.
- Extended the existing model manager with a device capability summary and per-model compatibility explanations. Downloads are disabled when current resources do not meet the conservative RAM/storage estimate.
- Added Arabic and English strings and unit tests for unsupported Android/ABI, low or unknown RAM, low storage, installed-model storage exemption, and recommendation fallback.
- These checks are advisory; they do not prove load success, translation quality, thermal stability, or acceptable latency. No model weights were downloaded or bundled, no APK was built, and TECNO CK7n testing remains outstanding.