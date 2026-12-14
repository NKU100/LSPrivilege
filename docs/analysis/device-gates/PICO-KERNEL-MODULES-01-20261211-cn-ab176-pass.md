# PICO-KERNEL-MODULES-01 device gate: China PICO 4 Ultra, PASS

Working tree on `codex/pico-4-ultra-cn`, based on `adfd2d84`.

## Scope

This gate verifies the direct App/Zygote path for a profile-selected KernelSU
module. At the time of this gate, a matching staged module on the Shizuku path
was rejected before native execution. The later
[PICO-I4-01 gate](PICO-I4-01-20261211-cn-ab176-pass.md) supersedes that
limitation and verifies Shizuku AIDL/PFD transfer.

## Device and artifacts

- PICO 4 Ultra China, PICO OS `5.15.8.U`, Android 14.
- Kernel `5.10.198-perf-g49587cd7a509-ab176`.
- Fingerprint
  `Pico/sparrow/sparrow:14/UKQ1.240321.001/1791402274:user/dev-keys`.
- Cold-boot ID `11096ce3-ef4b-403d-a653-7fb8268ecd2f`.
- Debug APK `LSPrivilege-v1.2(616)-arm64-v8a-debug.apk`, SHA-256
  `5d3c20ab1651fcaa6bdc88d20bbcbcc842ef3f908d5582cb583b22f77d153802`.
- The APK pulled from the installed package after the gate has the same
  SHA-256 and size of 22,551,600 bytes.
- Bundled KO SHA-256
  `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`,
  size 422208 bytes.
- Manager `me.weishu.kernelsu`, package UID 10137, versionCode 32750,
  versionName `v3.3.1-70-g24d0b541`.
- `ksud`: `3.3.1-70-g24d0b541 (uapi: 6)`, `uapi_version: 6`,
  `lkm: true`, `late_load: true`.

Before execution, `kernelsu` was absent from `/proc/modules`, `su` was
unavailable, SELinux was `Enforcing`, and no
`/data/local/tmp/.lsprivilege_module.*` file existed.

## Result

The App showed `受支持` and `配置已就绪`. One press of **执行** recorded:

- Two successful `select_stack` writes with `route_done status=0 clean=1/1`.
- `child is root!`.
- `zygote handoff selected; skipping W3`.
- `handoff: kernel module temp=/data/local/tmp/.lsprivilege_module.Vo1Pr4
  sha256=1b6c1970...e545c35d size=422208`.
- `zygote child=14769 exec submitted`.

The root script ran with `Seccomp: 0, Seccomp_filters: 0` and recorded:

```text
module source=victim path=/data/local/tmp/.lsprivilege_module.Vo1Pr4
module=/data/local/tmp/.lsprivilege_module.Vo1Pr4 file=-rw------- 1 root root 422208
late-load --module /data/local/tmp/.lsprivilege_module.Vo1Pr4
late-load exit=0
KernelSU module loaded
```

After the run:

- `/proc/modules` lists `kernelsu ... Live`.
- `su -c id` returns uid 0 with `u:r:ksu:s0`.
- SELinux is `Enforcing`.
- The victim temporary KO has been deleted.
- `/sys/fs/pstore` is empty.
- The boot ID is unchanged.
- KernelSU dmesg records `is_manager: 1` and
  `Crowning manager: uid=10137`.

## Failure found and corrected

The first B3b candidate copied and size-checked the KO but failed digest
verification. C `snprintf` converted `%%` in the source format string to one
`%`, so the generated script ran `${ACTUAL_SHA% *}` and retained a trailing
space. The implementation now uses `sha256sum -b`, which emits only the digest.
The corrected APK completed the gate above.

## Static checks

- `native-host-tests`, `host-attack-dataflow-test`, NDK native build,
  `lint-tidy`, `assembleDebug`, and `git diff --check` passed.
- Targeted staging/profile tests passed.
- The final host tests, targeted Kotlin tests, NDK `lsprivilege zygote-exec`
  build, `host-attack-dataflow-test`, `lint-tidy`, and `git diff --check`
  were rerun against the delivered working tree and passed.
- The full Kotlin suite reported `108 tests completed, 2 failed`.
  A clean `adfd2d84` baseline reported `99 tests completed, 2 failed` with the
  same existing `ExporterAgreementTest` and `ProfileMigrationEquivalenceTest`
  failures.
- `cmp_disasm.py` reports one reviewed page-relative instruction-shape change:
  both baseline and candidate access `g_exploit_session + 0x610`. The baseline
  uses `adrp 0x6c000 + ldr [x8]`; the candidate uses
  `adrp 0x6e000 + ldr [x8,#0x138]`. `g_exploit_session` remains `0x678` bytes.

## PICO UI harness

The virtual display sleeps when the headset is not worn. The gate used
UiAutomator with repeated `KEYCODE_WAKEUP` events. Accessibility `click()`
returned false, while `UiDevice.click()` on the same
`[779,842][821,869]` bounds started the run. Native and root logs confirm the
single execution.

## Evidence

Local evidence directory:
`$HOME/.codex/artifacts/lsprivilege-b3b-gate-20261211`

The directory retains the installed pre-B3b APK, final installed APK,
native/root-script logs, Manager and kernel state, `ksud` version, dmesg,
UIAutomator output, and APK-extracted native and KO identities.

- [Cold-boot native log](PICO-KERNEL-MODULES-01-20261211-cold.native.log)
- [Cold-boot root-script log](PICO-KERNEL-MODULES-01-20261211-cold.ksu.log)
- [Post-run root state](PICO-KERNEL-MODULES-01-20261211-cold.root-state.txt)
- [Manager state](PICO-KERNEL-MODULES-01-20261211-cold.manager-state.txt)
- [KernelSU dmesg](PICO-KERNEL-MODULES-01-20261211-cold.dmesg.txt)
- [ksud version and UAPI](PICO-KERNEL-MODULES-01-20261211-cold.ksud-version.txt)
- [UIAutomator output](PICO-KERNEL-MODULES-01-20261211-cold.uiautomator.log)
- [Installed APK checksum](PICO-KERNEL-MODULES-01-20261211-cold.installed-apk.sha256.txt)

The UiAutomator test JARs, exported XML files, and temporary stay-awake
settings were removed after collecting the evidence. KernelSU remains loaded,
the test boot ID is unchanged, and SELinux remains `Enforcing`.

## Redaction

Repository copies were sanitized before archival. Device serial numbers, email
addresses, network addresses, and local user paths are replaced with stable
placeholders. Raw full-system logcat or dmesg captures, where present, were
reduced to LSPrivilege, Zygote, KernelSU, module-loading, SELinux, seccomp, and
fault-related context. Unredacted source captures remain in private artifact
storage. Device model, firmware/build, kernel release, package UIDs,
SELinux/seccomp state, handoff result, module size, and public SHA-256 values
remain available for review.
