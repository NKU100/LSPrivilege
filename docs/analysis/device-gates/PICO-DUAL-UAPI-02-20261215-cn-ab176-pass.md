# PICO-DUAL-UAPI-02 device gate: release 632 UAPI 6/7 cold boots, PASS

## Scope

This gate verifies the signed release APK for PICO 4 Ultra China selecting the
KernelSU kernel module that matches the installed `ksud` UAPI version.

- Device: PICO 4 Ultra China, PICO OS `5.15.8.U`, Android 14.
- Kernel: `5.10.198-perf-g49587cd7a509-ab176`.
- Fingerprint:
  `Pico/sparrow/sparrow:14/UKQ1.240321.001/1791402274:user/dev-keys`.
- Profile: `5.10.198-perf-g49587cd7a509-ab176`.
- One clean cold boot with official KernelSU Manager `32750` (`uapi: 6`).
- One clean cold boot with official KernelSU Manager `32775` (`uapi: 7`).
- Both runs used one `PicoTapExecute2` activation of `执行`.

## APK and packaged modules

- APK: `LSPrivilege-v1.2(632)-arm64-v8a-release.apk`.
- APK SHA-256:
  `eccba2539824fc4dd7c8db018ae13777c43cbe1d159958f8be4931ec3e25ce6b`.
- APK size: `3,928,362` bytes.
- Build commit: `1d677142cbdbe4e4c4ab44ed85e408b99db0e6ec`.
- Installed base APK SHA-256 matched the built release APK.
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

All three modules are stored uncompressed in the release APK. The installed
release APK matched the built file, and its packaged KO digests matched the
source assets.

## UAPI 6 cold boot

- Manager: `me.weishu.kernelsu`, versionCode `32750`,
  versionName `v3.3.1-70-g24d0b541`.
- Boot ID: `3bc9e737-8b37-4239-b7ad-04cb5c4471bf`.
- Cold-boot prestate: uptime `17.43 s`, no `kernelsu` or `kernelpatch`
  module, no `su`, SELinux `Enforcing`, and a pre-created stale
  `/data/local/tmp/.lsprivilege_module.stale-check` file remained.
- UI verification reported `supportedAtTop=true`, `readyAtTop=true`, and
  `execute=true`.
- After one `PicoTapExecute2` activation, `kernelsu` became Live within 14 s.
- Native log selected
  `runtime kernel module sha256=1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d size=422208`.
- `kernel-module.json` recorded `loader=kernelsu`, `uapi=6`,
  `asset=kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko`,
  SHA-256 `1b6c1970...5c35d`, size `422,208`.
- The root script recorded `Seccomp: 0 Seccomp_filters: 0`, selected the
  installed `libksud.so`, executed `late-load --module`, exited `0`, and
  reported `KernelSU module loaded`.

Final state:

- Boot ID remained `3bc9e737-8b37-4239-b7ad-04cb5c4471bf`.
- `/proc/modules` listed `kernelsu 233472 1 - Live`.
- `su -c id` returned uid 0 with context `u:r:ksu:s0`.
- SELinux remained `Enforcing`.
- KernelSU recognized the Manager with `is_manager: 1` and crowned its UID.
- The stale file and root-owned temporary module were removed.
- App-private staging contained one verified KO with directory mode `0700`.
- No Manager package override existed in app preferences, proving automatic
  official-package matching.
- `/sys/fs/pstore` was empty.
- Dmesg contained no `Kernel panic`, `Oops:`, `Internal error:`, `BUG:`,
  invalid kernel access, or general protection fault.

## UAPI 7 cold boot

- Manager: `me.weishu.kernelsu`, versionCode `32775`,
  versionName `v3.3.2-8-g45deccab`.
- `libksud.so --version` reported
  `ksud 3.3.2-8-g45deccab (uapi: 7)`.
- Boot ID: `1a1ea532-103f-4ed6-9501-1c31b778a162`.
- Cold-boot prestate: uptime `16.78 s`, no `kernelsu` or `kernelpatch`
  module, no `su`, SELinux `Enforcing`, and the stale file remained.
- UI verification reported `supportedAtTop=true`, `readyAtTop=true`, and
  `execute=true`.
- After one `PicoTapExecute2` activation, `kernelsu` became Live within 14 s.
- Native log selected
  `runtime kernel module sha256=60b1d2f92588560ea47c7d09e55d4ba36279c1c3b5e163e4b98c68579076c227 size=447584`.
- `kernel-module.json` recorded `loader=kernelsu`, `uapi=7`,
  `asset=kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi7.ko`,
  SHA-256 `60b1d2f9...6c227`, size `447,584`.
- The root script recorded `Seccomp: 0 Seccomp_filters: 0`, selected the
  installed `libksud.so`, executed `late-load --module`, exited `0`, and
  reported `KernelSU module loaded`.

Final state:

- Boot ID remained `1a1ea532-103f-4ed6-9501-1c31b778a162`.
- `/proc/modules` listed `kernelsu 249856 1 - Live`.
- `su -c id` returned uid 0 with context `u:r:ksu:s0`.
- SELinux remained `Enforcing`.
- KernelSU recognized the Manager with `is_manager: 1` and crowned its UID.
- The stale file and root-owned temporary module were removed.
- App-private staging contained one verified KO with directory mode `0700`.
- No Manager package override existed in app preferences.
- `/sys/fs/pstore` was empty.
- Dmesg contained no kernel fault markers.

## Final device state

- Installed LSPrivilege: versionCode `632`, versionName `1.2`.
- Installed Manager: `32775` / `v3.3.2-8-g45deccab`.
- Loaded module: `kernelsu 249856 1 - Live`.
- `su -c id`: uid 0, context `u:r:ksu:s0`.
- SELinux: `Enforcing`.
- `/sys/fs/pstore`: empty.

## Static validation

- Commit `c9b33fa5`: `:profile-core:test --rerun-tasks` and the CI app
  integration test set passed.
- Commit `9e589776`: built-in profile, staging, capability, controller
  isolation, and projection tests passed. Profile export produced 84 profiles.
  The debug APK contained all three KO assets with matching sizes and digests.
- Commit `1d677142`: documentation-only change.
- Release build passed, and `apksigner` verified APK Signature Scheme v3 with
  the expected release certificate.

## Evidence

Raw local evidence:

`$HOME/.codex/artifacts/lsprivilege-dual-uapi-release-632-20261215`

Primary files:

- `apk.sha256.txt`
- `apk-signer.txt`
- `apk-badging.txt`
- `apk-contents.txt`
- `installed-vs-built.sha256.txt`
- `uapi6-cold-prestate.txt`
- `uapi6-ui-verify.txt`
- `uapi6-run-trigger.txt`
- `uapi6-staging.txt`
- `uapi6-native.log`
- `uapi6-ksu.log`
- `uapi6-poststate.txt`
- `uapi6-dmesg.txt`
- `uapi7-cold-prestate.txt`
- `uapi7-ui-verify.txt`
- `uapi7-run-trigger.txt`
- `uapi7-staging.txt`
- `uapi7-native.log`
- `uapi7-ksu.log`
- `uapi7-poststate.txt`
- `uapi7-ksud-version.txt`
- `uapi7-dmesg.txt`
