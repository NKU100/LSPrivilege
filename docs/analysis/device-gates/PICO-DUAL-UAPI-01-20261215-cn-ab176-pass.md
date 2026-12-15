# PICO-DUAL-UAPI-01 device gate: KernelSU UAPI 6 and UAPI 7 cold boots, PASS

## Scope

This gate verifies that the PICO 4 Ultra China profile selects the matching
KernelSU kernel module from the installed `ksud` UAPI version.

- Device: PICO 4 Ultra China, PICO OS `5.15.8.U`, Android 14.
- Kernel: `5.10.198-perf-g49587cd7a509-ab176`.
- Fingerprint:
  `Pico/sparrow/sparrow:14/UKQ1.240321.001/1791402274:user/dev-keys`.
- Profile: `5.10.198-perf-g49587cd7a509-ab176`.
- `fallback_to_loader_default = false`.
- One clean cold boot for KernelSU UAPI 6 and one for KernelSU UAPI 7.
- Both runs used one `PicoTapExecute2` activation of `执行`.

## APK and packaged modules

- APK: `LSPrivilege-v1.2(629)-arm64-v8a-debug.apk`.
- APK SHA-256:
  `ebeabe45f078a9e53019bf767dc0e314cb9f2886321d08dfe4ac43051233e65b`.
- APK size: `23,197,919` bytes.
- Installed base APK SHA-256 matched the built APK.
- Signer: `CN=LSPrivilege PICO Local Release`.
- Signer certificate SHA-256:
  `9bda5db9bd7a7353fb8bf8a1e0595e2a390ae6500d93b533f5be33d34108e7e8`.
- KernelSU UAPI 6 module:
  `kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko`,
  `422,208` bytes, SHA-256
  `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`.
- KernelSU UAPI 7 module:
  `kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi7.ko`,
  `447,584` bytes, SHA-256
  `60b1d2f92588560ea47c7d09e55d4ba36279c1c3b5e163e4b98c68579076c227`.
- APatch module remains
  `kernel_modules/apatch/android12-5.10-pico-ab176.ko`,
  `178,496` bytes, SHA-256
  `9c05d1dc9d7e5a54d7a279a0adfac699029ca2b8692f28ca2783632c6a7666d5`.

The installed APK assets were verified by extracting the APK and checking the
two KernelSU module sizes and SHA-256 values. The PICO profile contained
KernelSU `uapi = 6`, KernelSU `uapi = 7`, and APatch entries, with
`fallback_to_loader_default = false`.

## UAPI 6 cold boot

- Manager: `me.weishu.kernelsu`, versionCode `32750`,
  versionName `v3.3.1-70-g24d0b541`.
- `ksud --version`:
  `ksud 3.3.1-70-g24d0b541 (uapi: 6)`.
- `ksud debug info`: `uapi_version: 6`, `runtime_mode: late-load`.
- Boot ID: `98afd1cc-d1e3-4e23-a05c-a2be911acd3b`.
- Before execution: no `kernelsu` or `kernelpatch` module, no `/system/bin/su`,
  SELinux `Enforcing`, and app-private files absent.
- UI verification reported `supportedAtTop=true`, `readyAtTop=true`, and
  `execute=true`.
- After one `PicoTapExecute2` activation, `kernelsu` became Live within 14 s.
- Native log selected
  `runtime kernel module sha256=1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d size=422208`.
- `kernel-module.json` recorded `loader=kernelsu`, `uapi=6`,
  `asset=kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko`,
  SHA-256 `1b6c1970...5c35d`, size `422,208`.
- Root script recorded `Seccomp: 0 Seccomp_filters: 0`, selected the installed
  `libksud.so`, executed `late-load --module`, exited `0`, and reported
  `KernelSU module loaded`.

Final state:

- Boot ID remained `98afd1cc-d1e3-4e23-a05c-a2be911acd3b`.
- `/proc/modules` listed `kernelsu 233472 1 - Live`.
- `su -c id` returned uid 0 with context `u:r:ksu:s0`.
- SELinux remained `Enforcing`.
- KernelSU recognized the Manager with `is_manager: 1` and crowned uid `10137`.
- No root-owned temporary `.lsprivilege_module.*` remained.
- Dmesg contained no panic, Oops, BUG, internal error, or invalid kernel access.

## UAPI 7 cold boot

- Manager: `me.weishu.kernelsu`, versionCode `32775`,
  versionName `v3.3.2-8-g45deccab`.
- `ksud --version`:
  `ksud 3.3.2-8-g45deccab (uapi: 7)`.
- `ksud debug info`: `uapi_version: 7`, `runtime_mode: late-load`.
- Boot ID: `d57b2417-e9b7-41c3-ac15-4c60d2ef8576`.
- Before execution: no `kernelsu` or `kernelpatch` module, no `/system/bin/su`,
  SELinux `Enforcing`.
- UI verification reported `supportedAtTop=true`, `readyAtTop=true`, and
  `execute=true`.
- After one `PicoTapExecute2` activation, `kernelsu` became Live within 14 s.
- Native log selected
  `runtime kernel module sha256=60b1d2f92588560ea47c7d09e55d4ba36279c1c3b5e163e4b98c68579076c227 size=447584`.
- `kernel-module.json` recorded `loader=kernelsu`, `uapi=7`,
  `asset=kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi7.ko`,
  SHA-256 `60b1d2f9...6c227`, size `447,584`.
- Root script recorded `Seccomp: 0 Seccomp_filters: 0`, selected the installed
  `libksud.so`, executed `late-load --module`, exited `0`, and reported
  `KernelSU module loaded`.

Final state:

- Boot ID remained `d57b2417-e9b7-41c3-ac15-4c60d2ef8576`.
- `/proc/modules` listed `kernelsu 249856 1 - Live`.
- `su -c id` returned uid 0 with context `u:r:ksu:s0`.
- SELinux remained `Enforcing`.
- KernelSU recognized the Manager with `is_manager: 1` and crowned uid `10137`.
- No root-owned temporary `.lsprivilege_module.*` remained.
- `/sys/fs/pstore` was empty.
- Dmesg contained no panic, Oops, BUG, internal error, or invalid kernel access.

## Final device state

- Boot ID: `d57b2417-e9b7-41c3-ac15-4c60d2ef8576`.
- Installed Manager: `32775` / `v3.3.2-8-g45deccab`.
- Loaded module: `kernelsu 249856 1 - Live`.
- `su -c id`: uid 0, context `u:r:ksu:s0`.
- SELinux: `Enforcing`.
- `/sys/fs/pstore`: empty.

## Static validation

- `./gradlew :profile-core:test --rerun-tasks` passed.
- CI app integration test set, including `KernelModuleVersionProbeTest`,
  passed.
- Full `./gradlew :app:testDebugUnitTest` ran 165 tests with only the two
  pre-existing fixture failures:
  `ExporterAgreementTest` and `ProfileMigrationEquivalenceTest`.

## Evidence

Raw local evidence:

`$HOME/.codex/artifacts/lsprivilege-dual-uapi-gate-20261215`

Primary files:

- `installed-vs-built.sha256.txt`
- `uapi6-cold-prestate.txt`
- `uapi6-ui-verify.txt`
- `uapi6-run-trigger.txt`
- `uapi6-native.log`
- `uapi6-ksu.log`
- `uapi6-poststate.txt`
- `uapi6-ksud-debug-info.txt`
- `uapi7-cold-prestate.txt`
- `uapi7-ui-verify.txt`
- `uapi7-run-trigger.txt`
- `uapi7-native.log`
- `uapi7-ksu.log`
- `uapi7-poststate.txt`
- `uapi7-ksud-debug-info.txt`
- `gate-summary.txt`
- `device-final-state.txt`
