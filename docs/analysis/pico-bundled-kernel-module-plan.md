English | [简体中文](pico-bundled-kernel-module-plan_ZH.md)

# PICO 4 Ultra one-click root module packaging plan (2026-12-11)

Status: implementation complete. The PICO profile now ships KernelSU UAPI 6,
KernelSU UAPI 7, and APatch candidates. The KernelSU direct/Zygote/Shizuku paths passed device gates
on 2026-12-11 and the signed release gate on 2026-12-14. The APatch candidate
passed cold-boot loading, AndroidPatch installation, and reboot persistence
gates on 2026-12-15, and the signed release 629 APK passed clean dual-loader
cold boots on the same day. On 2026-12-15 the profile was extended to carry
separate KernelSU UAPI 6 and UAPI 7 modules.

## Confirmed decisions

- Profiles declare loader candidates in a `kernel_modules` array.
- Candidates are runtime alternatives. One run selects at most one candidate and loads one module.
- KernelSU candidates require a positive `uapi`, and `(loader, uapi)` must be
  unique. APatch has no UAPI selector and remains single-candidate.
- The boolean `fallback_to_loader_default` controls whether a missing matching candidate invokes the loader's default path.
- The field defaults to `true`, preserving manager-default behavior for GKI and existing profiles.
- A matched candidate with a missing file, wrong size, or wrong SHA-256 fails closed. Silent fallback is prohibited.
- The PICO profile declares three runtime alternatives: KernelSU UAPI 6,
  KernelSU UAPI 7, and APatch. One run selects one matching candidate.
- Automatic selection keeps the `ManagerScanner` order, so an installation with both Manager families selects the KernelSU-family candidate unless the user explicitly selects APatch.
- Profile-driven `kernelsu` candidates match only the official release package
  `me.weishu.kernelsu`. KernelSU PR builds and downstream forks use the
  loader-default path when allowed.
- The APatch candidate loads a firmware-specific KernelPatch module through `apd late-load --module`. The APatch Manager, `libapd.so`, and AndroidPatch userspace installation remain user-managed.
- Profiles do not store the Manager package, Manager certificate, or daemon digest.
- A paired set means that the Manager, daemon, and KO use one source baseline, the KO contains the target Manager certificate size and digest, kernel and daemon UAPI versions match, and the Manager appid gate passes.
- Certificate identity belongs only to the KO build and gate record. It does not enter the profile and LSPrivilege does not pre-validate it at runtime.
- No `LSPRIVILEGE_MODULE_LOADER` or other module-configuration environment variable is added.
- Kotlin selects the loader, daemon, and candidate before W1.
- When a profile selects an explicit module, Kotlin also verifies before W1
  that the loader's `late-load --help` advertises `--module`.
- Direct and Shizuku execution must consume the same resolution result.
- Automatic Manager selection chooses the first installed daemon with a matching candidate. Explicit selection checks only the selected Manager.
- `kernel_modules` and `fallback_to_loader_default` belong only to built-in profiles and never enter editing results.

## Current state and baseline

- Branch `codex/pico-4-ultra-cn` is based on `e696b1fa`. The recommendation
  propagation fix (`3da59d0c`) and invalid-override recovery fix (`4d07d2f`) are
  committed. The final release gate uses the clean `4d07d2fa` build.
- PICO-ZYGOTE-01 passed twice on PICO OS `5.15.8.U`, kernel `5.10.198-perf-g49587cd7a509-ab176`, after independent cold boots.
- The current branch APK contains the PICO profile, `libzygote_exec.so`, the firmware-specific KO, the GPL notice, and digests. The direct/Zygote path selects, verifies, stages, and loads the APK asset.
- The PICO profile sets `fallback_to_loader_default = false`, so its matching candidate never consults the Manager-sibling `libksud_module.so`. The sibling path remains only as the existing default for profiles without an explicit candidate.
- I1 resolves Manager, daemon, loader, and candidate into one `RootLoadPlan` before W1. The I1 gate APK SHA-256 is `1c054e7e79397031f9334a8c0231d3fe9a447c4bdfb3f6826c0f3ba8c8e57315`.
- I2 performs a read-only capability probe after I1 when a candidate is
  selected. An upstream `ksud` without `--module` fails before native and W1;
  profiles that use the loader-default path do not probe. The I2 gate APK
  SHA-256 is
  `09a015140eba01ad96b4f3c8a819cdb468775511b6768f1ec49103b97fb3996c`.
- I3 makes a Kotlin-selected daemon authoritative in the root script. A
  non-empty `LSPRIVILEGE_KSUD` is checked and classified directly, while a
  missing or non-executable path exits before any Manager discovery. The I3
  APK SHA-256 is
  `1b6b64d1d354354c2aae40684443f63ed50b759cfebde519268173c12b7ccd11`.
- I5 makes the binary packaging contract explicit. Kotlin opens the APK asset
  with `AssetManager.ACCESS_STREAMING`, while `.ko` entries are packaged
  uncompressed. The I5 APK keeps the KO as a 422,208-byte `Stored`
  entry. Its I5 APK SHA-256 is
  `5d3bdc0a0311775af1258dbf75bfcf80f1057a83a3ab631457eaeb85d3464664`.
- The final B3b cold-boot gate used boot ID `11096ce3-ef4b-403d-a653-7fb8268ecd2f`, with `kernelsu` loaded, `su` returning uid 0, and SELinux `Enforcing`.
- KernelSU explicit-module PR #4054 remains `OPEN` and `BLOCKED`. The current release uses the paired Manager, paired `ksud`, and PICO KO without depending on that PR being merged.
- At the UAPI 6 gate, the module in memory and the module embedded in the Manager were both `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`, size 422,208 bytes, vermagic `5.10.198-perf-g49587cd7a509-ab176 SMP preempt mod_unload modversions aarch64`, kernel version 32750, UAPI 6.
- The UAPI 6 gate used Manager APK `259932519500a7317df7bcece9089f924f39410ee204e6f119e1bbd7307028bf`, version `32750` / `v3.3.1-70-g24d0b541`, package UID 10137. Its daemon was `62536f2a47b98846c48040632da0571477b3ca220a19f15d671b29242e997345`, UAPI 6.
- The current Manager certificate is `CN=NKU100 KernelSU PICO CN`, DER size `0x316`, digest `483fce18e3981356fe579f2f01ba7ac084239cd2426deafb4859eeca5f88a551`. The APK and KO now use the same certificate, so the kernel certificate buffer does not need enlarging.
- Two cold-boot gates on 2026-12-11 passed `38/38`, recording `is_manager: 1`, `Crowning manager: uid=10137`, and `manager_appid=10137`. The kernel recognizes the Manager identity.
- `0ad81625125530104c8b20ea43328375c95bc7d9f1533e752304a6d71d43fcb8`, `b9a56c49e7e28bec3d603f9437d68873d09870f467ba6bbb86c659939ce40b04`, and `95962b11aeef4dc8832d777448f86ccfb2369ab9ac7f7499b827113073d96e2e` form the historical 2026-12-03 set and are not part of the current release combination.
- The original UAPI 6 candidate satisfies the ab176 layout and Manager identity and is packaged as the APK asset. All reviewed follow-up items are closed.
- The final release-check APK `1d84326739d35173da5278d9f5fdc0f847ba0a0cf7f8d6dfc061b9bb46e488e1` passed a one-tap cold-boot gate on boot ID `d0a9e2c8-b8e4-4484-9b8c-e9914a6cd871`, including KernelSU loading, root, SELinux restoration, and cleanup.
- The 2026-12-12 CR-hardened APK has SHA-256
  `c5964380ece964b3404ee3d8907d1bd6c7de517ad688fac58b889133b6437031`.
  It passed a one-tap cold-boot gate on boot ID
  `5d3093ea-4b6b-44f3-8073-44f2d135e5b5`, including shared run
  exclusion, shell quoting, Manager path binding, fail-closed module
  validation, stale-module cleanup, portable digest extraction, and the
  override-reset recovery path.
- The temporary prerelease at <https://github.com/NKU100/KernelSU/releases/tag/pico-ab176-lateload-20261210> now carries the CI certificate build, and its three assets match `SHA256SUMS`. It is the build input for packaging.
- The signed release `LSPrivilege-v1.2(627)-arm64-v8a-release.apk` has SHA-256
  `c29bf76aefec1ef5a10a7e79add7e2b30a3cfc384380cc1a9e4949f0235b08a6`.
  It passed on cold-boot ID `e34c620c-f99f-4b20-ae00-be919d942dba` with the
  recommendation-driven Zygote switch, embedded KO staging, KernelSU late-load,
  and invalid-override recovery.
- The PICO profile now also declares an `apatch` candidate with
  `kernel_modules/apatch/android12-5.10-pico-ab176.ko`, SHA-256
  `9c05d1dc9d7e5a54d7a279a0adfac699029ca2b8692f28ca2783632c6a7666d5`, and
  size `178496` bytes. It is built directly from KernelPatch `0.14.0`
  (`48c21d793958d9f026c85ef815283718fc5cacdd`) against the PICO `5.15.8.U`
  kernel headers and configuration.
- Official APatch `11307` ships a KernelPatch KO built for a different
  `task_struct.cred` offset (`0x780` versus PICO `0x880`). The APatch Manager
  and `libapd.so` are unchanged; LSPrivilege supplies the firmware-specific KO
  through the official `apd late-load --module` interface.
- APatch `11307` (`me.bmax.apatch`, package UID `10125`) passed a cold-boot
  one-tap load of the custom KO, verified `SUPERCALL_HELLO`, `/system/bin/kp`
  uid 0, Manager crowning, and SELinux restoration. AndroidPatch was installed
  through the Manager UI to `/data/adb/ap` (`apd 11307`, `su_path`
  `/system/bin/su`) and survived a reboot. After reboot, LSPrivilege loaded the
  custom KO again and `/system/bin/su` returned uid 0 while SELinux remained
  `Enforcing`.
- The signed release `LSPrivilege-v1.2(629)-arm64-v8a-release.apk` has SHA-256
  `8046113ded886267094d0d447f692420778d2fb2d7fb4b8dd36627f700da53a8`.
  It passed clean cold boots for explicit APatch selection (boot ID
  `b5fb9cf6-822d-4790-a85c-f3068dffd322`) and automatic selection with both
  Managers installed (boot ID `9ac68023-369a-4779-8233-a950ef6f1392`), where
  the profile selected KernelSU by ManagerScanner priority.
- The dual-UAPI update renames the UAPI 6 asset to
  `kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko` and adds
  `kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi7.ko`, SHA-256
  `60b1d2f92588560ea47c7d09e55d4ba36279c1c3b5e163e4b98c68579076c227`, size
  `447584` bytes. The UAPI 7 module is built from KernelSU
  `45deccab55a5658c11156a186b459b1954b2c194` against the same PICO kernels
  and Manager certificate pin. LSPrivilege probes `ksud --version` before W1
  and selects the candidate whose `uapi` matches `(uapi: N)`.
  Clean dual-UAPI cold boots passed on 2026-12-15: UAPI 6 Manager `32750`
  selected `1b6c1970…` (boot `98afd1cc-d1e3-4e23-a05c-a2be911acd3b`), and
  UAPI 7 Manager `32775` selected `60b1d2f9…` (boot
  `d57b2417-e9b7-41c3-ac15-4c60d2ef8576`). Both runs ended with `kernelsu`
  Live, `su` uid 0, SELinux `Enforcing`, empty pstore, and no kernel fault
  markers. The archived record is
  `docs/analysis/device-gates/PICO-DUAL-UAPI-01-20261215-cn-ab176-pass.md`.
- The root script uses Manager discovery only when Kotlin did not provide a daemon. For the PICO run, the selected `libksud.so` path remained authoritative and the script recorded `manager source=selected` with no discovery fallback.

## Goals and constraints

The release path packages the tested PICO KernelSU and KernelPatch modules inside the LSPrivilege APK. The built-in profile declares loader-keyed APK assets and module identities. Kotlin identifies the installed manager, selects one matching candidate, verifies the APK resource, and hands the module to native.

The current PICO flow must be one tap. After installing the LSPrivilege APK and a supported root manager, the user opens LSPrivilege and presses **Run** once. Manager, daemon, loader, and candidate selection complete before W1. The flow then completes W1/W2, Zygote handoff, module loading, and SELinux restoration.

Module transport must not assume that root can read an app-private path. Both direct and Shizuku paths first turn the verified module into a regular file native can open. The rooted child then creates a root-owned temporary file during the handoff window.

When no candidate matches, GKI continues to use the Manager or loader's default module. A missing candidate stops before W1 only when the built-in profile explicitly sets `fallback_to_loader_default = false`.

## Non-goals

- Do not bundle or replace the KernelSU Manager application.
- Do not bundle a second `ksud` daemon.
- Do not validate the Manager package, certificate, or daemon digest in the profile.
- Do not depend on KernelSU PR #4054 being merged.
- Do not bundle or replace the APatch Manager, `libapd.so`, or AndroidPatch userspace files. The APatch candidate loads the installed daemon's explicitly built KernelPatch KO.
- Do not make root persistent across reboot.
- Do not modify KernelSU or its carrier APK for this batch.
- Do not send the PICO asset to an upstream pull request.
- Do not implement the generic support-pack format.
- Do not add support for international PICO firmware.
- Do not provide editing, imported overrides, or ordinary export for `kernel_modules` or `fallback_to_loader_default`.

## Current release combination and loader gate

The initial PICO release requires the paired KernelSU Manager to be installed and to provide `ksud`. LSPrivilege invokes only the installed daemon.

The current device combination has passed the KernelSU-side gate and the
LSPrivilege direct/Zygote one-click packaging flow. Shizuku transport remains
covered by the separate Shizuku gate below.

| Item | Observed value | Status |
|---|---|---|
| Manager APK | `259932519500a7317df7bcece9089f924f39410ee204e6f119e1bbd7307028bf` | Installed, CI certificate, recognized by the kernel |
| Manager package/version | `me.weishu.kernelsu`, `32750` / `v3.3.1-70-g24d0b541` | Package UID is 10137 |
| Manager certificate | Size `0x316`, digest `483fce18e3981356fe579f2f01ba7ac084239cd2426deafb4859eeca5f88a551` | Matches the current KO pin |
| Daemon | `62536f2a47b98846c48040632da0571477b3ca220a19f15d671b29242e997345` | UAPI 6 |
| Currently loaded KO | `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`, 422,208 bytes | Kernel 32750, UAPI 6, two cold gates 38/38 |
| Manager-embedded KO | `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`, 422,208 bytes | Same as the currently loaded module |
| Historical set | KO `0ad81625…`, daemon `b9a56c49…`, Manager `95962b11…` | Not part of the current combination |
| LSPrivilege KO candidate | `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`, 422,208 bytes | Direct/Zygote and Shizuku cold-boot gates passed |

### APatch candidate

The APatch path uses the official APatch Manager and its installed `libapd.so`,
with a firmware-specific KernelPatch KO selected by the profile. The APatch
Manager and AndroidPatch userspace files are not bundled in LSPrivilege.

| Item | Observed value | Status |
|---|---|---|
| Manager APK | `me.bmax.apatch`, official APatch `11307` (`6ccd02f`) | Installed, package UID `10125` |
| Manager APK SHA-256 | `ebe74d0c404d438bae4a3195708463ec70e9e4e54450b51a991cc9e735e57be5` | Official release APK |
| Daemon | `libapd.so`, 3,557,608 bytes, SHA-256 `0dda7b5297cdfdaf99c633fb1968845370b09302d2145bd5bc075e57ea676a63` | Provides `apd late-load --module` |
| Official embedded KO | Built for standard 5.10 GKI layout | Loads, but reads `task_struct.cred` at `0x780` instead of PICO `0x880`, so supercall auth fails |
| LSPrivilege APatch KO | `9c05d1dc9d7e5a54d7a279a0adfac699029ca2b8692f28ca2783632c6a7666d5`, 178,496 bytes | KernelPatch `0.14.0`, clean source, PICO headers/config, Ubuntu Clang 18.1.3 |
| AndroidPatch userspace | `/data/adb/apd`, `/data/adb/ap/bin/*`, version `11307`, `su_path=/system/bin/su` | Installed through Manager UI; survives reboot |
| Cold-boot result | `apd late-load --module` exit 0, `kernelpatch` Live, `su` uid 0, SELinux `Enforcing` | APatch validation APK and post-reboot persistence both passed |

The final combination must come from one source baseline and use this build order.

1. Pin the KernelSU source commit, complete patch, and UAPI.
2. Build and sign the Manager and daemon.
3. Extract the certificate DER size and SHA-256 from the final signed Manager.
4. Build the KO with the PICO `kheaders.tar.xz` and `kernel.config`, passing the final certificate size and digest through `KSU_EXPECTED_SIZE` and `KSU_EXPECTED_HASH`.
5. Confirm that the KO vermagic, kernel UAPI, daemon UAPI, and Manager certificate pin agree.
6. Write the final KO SHA-256 and size into the LSPrivilege profile, then build the installable APK.

The Manager package, version, certificate, and daemon digest are build and gate evidence only. They do not enter the profile and LSPrivilege does not pre-validate them at runtime. Successful module loading still does not prove that the Manager works. The gate must confirm the Manager appid, Manager identity flag, UAPI, root, and SELinux state. On failure, the flow must not fall back to the default module.

Before W1, the app uses `ManagerScanner` to identify the actual Manager and daemon, then selects a loader from the built-in profile candidates.

- When the user explicitly selects a Manager, only that Manager is checked. A missing daemon or missing candidate fails directly without falling back to another built-in Manager.
- Without an explicit selection, the stable `ManagerScanner` order is preserved and the first installed Manager matching a profile candidate is selected.
- A missing loader, unsupported candidate ID, or missing candidate with `fallback_to_loader_default = false` produces a visible precondition failure.
- Unsupported loader IDs are invalid profiles.
- With a selected candidate, `KernelModuleLoaderCapability` runs
  `<daemon> late-load --help` and requires the `--module` option. Probe failure
  is an explicit precondition error.

PICO-ONECLICK-01 must verify the Manager, daemon, PICO KO, and LSPrivilege APK built from one source baseline. Any Manager or daemon change requires extracting the new certificate identity, rebuilding the KO, and rerunning the gate.

## Approach

Add two fields that belong only to built-in profiles.

- `kernel_modules`: an array of loader candidates.
- `fallback_to_loader_default`: whether a missing matching candidate may invoke the loader's default path. The default is `true`.

Kotlin produces one `RootLoadPlan` before W1. It contains the selected daemon, loader ID, candidate module, expected size, and SHA-256. Direct and Shizuku execution both consume that same object.

Selection rules:

1. One matching candidate for the current loader: verify and prepare that single KO.
2. No matching candidate and fallback `true`: pass no explicit module and invoke the current loader default path.
3. No matching candidate and fallback `false`: stop before W1.
4. A matching candidate with a missing asset, invalid size, or invalid SHA-256: stop before W1 without fallback.
5. An explicitly selected Manager: do not try another Manager.

The current `kernelsu` explicit-module path ultimately runs `ksud late-load --module <root-owned-path>`. The default path keeps the existing `ksud late-load --kmi <kmi>` command.

The PICO release path does not consult the Manager-sibling `libksud_module.so`;
the generic fallback remains for profiles that do not declare a matching
candidate.

```mermaid
sequenceDiagram
    participant App as LSPrivilege App
    participant Service as Shizuku UserService
    participant Native as liblsprivilege
    participant Victim as Rooted victim
    participant Zygote as Zygote child
    participant Root as Root shell
    participant Ksud as Installed ksud
    App->>App: Resolve manager, daemon, loader and candidate
    alt Direct execution
        App->>App: Verify asset and stage app-private file
        App->>Native: --kernel-module staged path
    else Shizuku execution
        App->>Service: daemon path, module metadata and PFD
        Service->>Service: Verify and stage shell-owned file
        Service->>Native: --kernel-module staged path
    end
    Native->>Native: Open regular file and own read-only fd
    Native->>Victim: Inherit fd across victim fork
    Victim->>Victim: Create root-owned 0600 temp and copy fd
    Victim->>Zygote: Hand off with module path argv
    Zygote->>Root: Remote execve shell with module path
    Root->>Ksud: Run root script with module path argument
    Ksud->>Ksud: Verify size and SHA-256
    Ksud->>Ksud: late-load --module
    Ksud-->>Root: Load result
    Root-->>Native: Root-script log and module state
```

## Module transport

For direct execution, Kotlin opens the APK asset, verifies size and SHA-256 while streaming, and atomically writes an app-private staging file with mode `0600`. Native receives that path through a new CLI argument.

```text
--kernel-module <absolute-staged-path>
```

For Shizuku execution, the app uses the same `RootLoadPlan`, opens the APK asset, and passes the following over AIDL.

- The resolved daemon path.
- Loader ID, asset name, expected size, and SHA-256.
- A read-only `ParcelFileDescriptor`.

The UserService no longer scans Managers or resolves profiles independently. It writes the PFD to a shell-owned staging file, verifies size and SHA-256, and passes the path to native through the same CLI argument.

Before W1, native opens the staging file, confirms that it is a regular file with the declared size, and owns a read-only fd. A process-level runtime object owns the fd, which crosses only the victim fork to the uid=0 victim created after W2.

Before execing the Zygote helper, the uid=0 victim performs the following steps.

1. Create a root-owned temporary file under `/data/local/tmp` with `mkstemp`, mode `0600`.
2. Copy the complete module from the inherited fd starting at offset zero and `fsync` it.
3. Pass the temporary path as the first root-script argument to `/system/bin/sh`.
4. Exec the Zygote helper only after the copy and verification inputs are prepared.
5. On copy failure, delete the temporary file and terminate handoff without invoking the default module path.

The child created by the Zygote helper inside `zygote64` does not inherit any LSPrivilege fd. It receives only the root-owned temporary path and passes that path to the root shell through remote `execve`. Remote argv and env strings must stay inside the fixed scratch area and must be rejected when they exceed its length limit.

The root script reads the module path from `$1`, verifies size and SHA-256 again, and then invokes `ksud late-load --module "$1"`. It deletes the temporary file on exit. Missing `sha256sum` or a failed digest check must stop the run.

This design does not require root to read an app-private path and does not embed module bytes in the root script. The root-script buffer is currently 12,288 bytes. Implementation must add a script-length check so the new argument and verification logic cannot exceed that limit.

## Profile module contract

`kernel_modules` is a loader candidate array in a built-in profile. `loader`
identifies the kernel-module compatibility family used for candidate matching.
Daemon execution is tracked separately.

The final profile block may be filled only after the gate passes. The following shape is illustrative and is not a committable profile.

```hocon
fallback_to_loader_default = false

kernel_modules = [
  {
    loader = "kernelsu"
    uapi = 6
    asset = "kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko"
    sha256 = "<final gated build SHA-256>"
    size = <final gated build size>
  }
  {
    loader = "kernelsu"
    uapi = 7
    asset = "kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi7.ko"
    sha256 = "<final gated build SHA-256>"
    size = <final gated build size>
  }
]
```

`sha256` and `size` must come from the same gate-passing file. The current
KernelSU candidates are `1b6c1970…` (422,208 bytes, UAPI 6) and `60b1d2f9…`
(447,584 bytes, UAPI 7). Do not use the historical `eb4c4df4…`, `977fdb0e…`,
`01d689f2…`, or `0ad81625…`.

`fallback_to_loader_default` is a strict boolean and defaults to `true`. `true` allows the loader's default path when no candidate matches. `false` requires a candidate for the selected loader. The field handles only the absence of a candidate and never masks a candidate validation failure.

`loader` is an extensible lowercase token. The implemented values are
`kernelsu` and `apatch`. Every `kernelsu` candidate must provide a positive
integer `uapi`; LSPrivilege runs `ksud --version` and matches `(uapi: N)`.
`apatch` must not provide `uapi`. `asset` must match
`kernel_modules/<loader>/[A-Za-z0-9._-]+\.ko`, and the directory segment must
equal the candidate's loader ID. Path traversal and symlinks are invalid.
`sha256` must contain 64 lowercase hexadecimal characters. `size` must be
between 1 byte and 8 MiB.

The profile does not contain a Manager package, Manager certificate, or daemon SHA-256.

## Editing, import, and export boundary

The KO is a firmware-specific runtime component. It is neither general profile geometry nor a user-editable parameter.

- `ProfileResolver.KnownTopLevel` accepts both fields so built-in profiles pass structural validation.
- `ProfileMerger` rejects both fields in imported profiles or sparse overrides. It neither ignores them silently nor allows them to override built-in values.
- `ProfileConfig` does not add module fields, keeping KO configuration out of the advanced editor, edit sessions, and saved results.
- `BuiltinProfileCatalog` exposes a separate typed `KernelModulePlan` for the repository to read before W1.
- The advanced editor, save-modified, ordinary export, and user-profile export omit both fields.
- Debug gates write the effective module plan to a separate `kernel-module.json` rather than back into an importable `profile.conf`.
- The PRIV1 native document does not add the candidate array. `exportKernelProfiles` continues to serialize only the existing numeric profile.

## Module identity and provenance

Before implementation is accepted, the module notice and gate record must lock the final build identity. Existing artifacts are investigation evidence only.

| Artifact | SHA-256 and size | Confirmed information | Status |
|---|---|---|---|
| Current candidate KO | `1b6c1970…5c35d`, 422,208 bytes | Source `24d0b541`, clean detached worktree, Ubuntu Clang 18.1.3, ab176 headers/config, kernel 32750, UAPI 6, certificate `483fce18…` | Passed two cold gates 38/38, ready for LSPrivilege packaging |
| Manager-embedded KO | `1b6c1970…5c35d`, 422,208 bytes | Same as the current candidate KO | Consistent with the Manager |
| Historical paired KO | `0ad81625…fcb8`, 413,336 bytes | Pins `483fce18…`, matching historical Manager `95962b11…` and daemon `b9a56c49…` | Superseded by the current candidate |
| Official generic KO | `11373ebe…6256`, 379,016 bytes | Android Clang 12.0.5 `r416183b`, generic `android12-5.10` KMI | Reboots PICO during syscall tracepoint initialization |

The final KO notice must record the following information.

- The exact source commit, complete patch, and KernelSU UAPI.
- PICO OS 5.15.8.U `kheaders.tar.xz` and `kernel.config`.
- The final signed Manager certificate DER size and SHA-256.
- `KSU_EXPECTED_SIZE`, `KSU_EXPECTED_HASH`, vermagic, and the complete binary-generation command.
- Compiler, build container or host, linker, and strip-tool versions.
- The SHA-256 and size of the final file packaged in the APK.

The local Android NDKs contain Android Clang 14.0.7, 19.0.0, and 21.0.0. Official KernelSU userspace builds use NDK clang for `ksud` and `ksuinit`. Official LKM builds use the `ghcr.io/ylarod/ddk-min` container and run `CC=clang make`. `android12-5.10` maps to `clang-r416183b`, and the official v3.3.1 KO `.comment` confirms Android Clang 12.0.5.

`clang-r416183b` is not installed locally. Existing PICO KOs and the Lima `ksu-ab176` build environment use Ubuntu Clang 18.1.3. The first release should pin this known-working toolchain and record its complete version and command. An official-DDK toolchain comparison is a separate build and does not block the first gate.

The license notice must not simply say "module license GPL-2.0". It must list the repository-root `LICENSE`, SPDX identifiers from the relevant source files, and the module's `MODULE_LICENSE("GPL")`, and provide the corresponding license texts with the APK asset and release notes.

## Change list

The following paths implement the responsibility split for module selection and transfer.

- `KernelModuleModels.kt` stores `RootLoadPlan`, `KernelModulePlan`, and candidate types, unifying daemon, loader, asset, size, and digest resolution for direct and Shizuku execution.
- `KernelModuleStager.kt` opens the APK asset, verifies size and SHA-256 while streaming, atomically writes a `0600` staging file, and cleans failed results.
- `kernel_module_transfer.{h,cpp}` makes native own the read-only fd while the post-W2 uid=0 victim copies it into a root-owned `0600` temporary file before execing the Zygote helper, then performs `fsync`, digest verification, argument passing, and cleanup.

| File | Change | Reason |
|---|---|---|
| `app/src/main/assets/kernel_profiles/5.10.198-perf-g49587cd7a509-ab176.conf` | Add built-in `kernel_modules` and fallback | Make the built-in profile the candidate-selection authority |
| `app/src/main/assets/kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko`, `android12-5.10-pico-ab176-uapi7.ko` | Add the UAPI 6 and UAPI 7 candidate modules | Remove the Manager-sibling layout dependency and support both KernelSU UAPI generations |
| `app/src/main/assets/kernel_modules/NOTICE.md` | Record source, patch, licenses, and toolchain | Satisfy redistribution and reproducibility requirements |
| `app/src/main/assets/kernel_modules/SHA256SUMS` | Record the packaged module digest | Make APK inspection mechanically checkable |
| `profile-core/src/main/kotlin/org/lsposed/lsprivilege/data/profile/ProfileResolver.kt` | Accept and validate both built-in fields | Prevent built-in profiles from being rejected as unknown fields |
| `profile-core/src/main/kotlin/org/lsposed/lsprivilege/data/profile/KernelModuleLoaders.kt` | Centralize implemented loader IDs | Keep validation and runtime mapping aligned |
| `profile-core/src/main/kotlin/org/lsposed/lsprivilege/data/profile/ProfileMerger.kt` | Reject module fields in imported profiles and overrides | Prevent user content from overriding firmware-specific module policy |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/BuiltinProfileCatalog.kt` | Expose a typed `KernelModulePlan` | Keep the editing model separate from the runtime module plan |
| `app/src/main/kotlin/org/lsposed/lsprivilege/domain/model/KernelModuleModels.kt` | Add `KernelModulePlan` and candidate types | Unify direct and Shizuku resolution results |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/KernelModuleStager.kt` | Verify and stage the direct module | Own atomic writes, digests, and cleanup |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/ManagerScanner.kt` | Add strict explicit-Manager resolution | Prevent fallback to another Manager after an explicit selection fails |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/RootLoadPlanResolver.kt` | Co-resolve Manager, daemon, loader, and candidate | Make automatic and explicit selection deterministic |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/KernelModuleLoaderCapability.kt` | Probe the explicit-module option before W1 | Keep an incompatible daemon out of the attack flow |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/AndroidLSPrivilegeRepository.kt` | Produce the shared `RootLoadPlan` and pass the CLI argument | Make both execution paths use the same selection |
| `app/src/main/aidl/org/lsposed/lsprivilege/shizuku/ILSPrivilegeUserService.aidl` | Pass daemon, module metadata, and PFD | Avoid independent UserService resolution |
| `app/src/main/kotlin/org/lsposed/lsprivilege/shizuku/ShizukuExploitRunner.kt` | Pass the app-resolved plan and PFD | Preserve direct/Shizuku consistency |
| `app/src/main/kotlin/org/lsposed/lsprivilege/shizuku/LSPrivilegeUserService.kt` | Stage the shell-owned module and start native | Keep the shell path from reading an app-private file |
| `src/core/main.cpp` | Add `--kernel-module <path>` | Avoid adding a module environment variable |
| `src/core/session/runtime_config.{h,cpp}` | Own the CLI-provided module path and read-only fd | Manage the module as process input |
| `src/core/session/kernel_module_transfer.{h,cpp}` | Verify, copy, and clean the root-owned temporary module | Avoid root reads of an app-private path |
| `src/core/session/victim_process.cpp` | Copy the module in the post-W2 uid=0 victim and pass the script argument | Prepare the root-owned file before execing the Zygote helper |
| `src/core/session/ptrace_zygote_exec.c` | Validate the new remote-exec argument | Preserve Zygote handoff argument consistency |
| `src/core/attack/ops.cpp` | Read the module from `$1`, verify, load, and clean | Remove the Manager-sibling module probe |
| `src/core/tests/kernel_module_transfer_test.cpp` | Test fd, copy, digest, and cleanup | Lock the native transport contract |
| `app/src/test/kotlin/org/lsposed/lsprivilege/data/RootLoadPlanResolverTest.kt` | Test candidate matching, fallback, and explicit selection | Lock the runtime loader policy |
| `app/src/test/kotlin/org/lsposed/lsprivilege/data/KernelModuleLoaderCapabilityTest.kt` | Test help parsing, failure, and default-path bypass | Lock the explicit-module preflight |
| `app/src/test/kotlin/org/lsposed/lsprivilege/data/KernelModuleStagerTest.kt` | Test direct staging | Lock the app-side file contract |
| `app/src/test/kotlin/org/lsposed/lsprivilege/data/KernelModuleIsolationTest.kt` | Test editing, import, save, and export isolation | Prove the KO stays out of editing results |
| `app/src/test/kotlin/org/lsposed/lsprivilege/shizuku/KernelModuleTransferTest.kt` | Test AIDL/PFD staging | Lock the Shizuku transport contract |
| `docs/kernel_profiles/PROFILE_SCHEMA.md` | Document the built-in module fields | Keep the schema reference current |
| `docs/kernel_profiles/PROFILE_SCHEMA_ZH.md` | Document the built-in module fields | Keep both languages synchronized |
| `docs/analysis/device-gates/PICO-ONECLICK-01.md` | Record the final installed-APK device gate | Tie release claims to device evidence |

## Data flow and control flow differences

Current flow:

```text
installed manager directory
  -> libksud_module.so beside libksud.so
  -> root script
  -> ksud late-load --module
```

Target direct flow:

```text
built-in profile
  -> shared RootLoadPlan
  -> explicit-module capability preflight
  -> verified app-private staging file
  -> native --kernel-module
  -> inherited read-only fd in the post-W2 uid=0 victim
  -> root-owned temporary module
  -> root script argument
  -> ksud late-load --module
```

Target Shizuku flow:

```text
built-in profile
  -> shared RootLoadPlan
  -> explicit-module capability preflight
  -> AIDL metadata and ParcelFileDescriptor
  -> verified shell-owned staging file
  -> native --kernel-module
  -> inherited read-only fd in the post-W2 uid=0 victim
  -> root-owned temporary module
  -> root script argument
  -> ksud late-load --module
```

Invariants:

- A profile may omit `kernel_modules`, preserving the existing default path.
- Every KernelSU candidate requires `uapi`, and `(loader, uapi)` must be
  unique. A missing or mismatched UAPI is not a candidate match.
- `apatch` is single-candidate and does not accept `uapi`.
- An unsupported loader ID invalidates the profile.
- A candidate selects an asset only from its own loader directory.
- A matched candidate cannot run with an unverified or missing module.
- When no candidate matches and fallback is `false`, execution cannot proceed.
- When no candidate matches and fallback is `true`, the loader default path is used.
- An explicitly selected Manager does not fall back to another Manager.
- An explicit candidate continues only when its loader help advertises
  `--module` and the probe succeeds.
- The loader-default path with no candidate does not require `--module`
  capability.
- Direct and Shizuku use the same daemon, loader, and candidate resolution result.
- The module path travels through a CLI argument, not a new environment variable.
- Root does not read an app-private staging path.
- The root-owned temporary module is a regular file with mode `0600` and is cleaned on exit.
- One run loads at most one profile candidate module.
- The Zygote helper path and W1/W2 route machinery are unchanged.

## Compatibility and rollback

Existing profiles continue through the current Manager default path when `kernel_modules` is absent. The default `fallback_to_loader_default = true` preserves GKI and unconfigured-profile behavior.

Module fields come only from built-in profiles. Imported profiles, sparse overrides, the advanced editor, and ordinary export cannot create or override them.

Rollback removes the built-in fields, KO asset, staging, CLI argument, AIDL/PFD arguments, native transfer, and root-script argument. PRIV1, Zygote, W1/W2, and the existing Manager default path remain unchanged.

After KernelSU PR #4054 merges, the paired `ksud` can be replaced with the upstream Manager's `late-load --module`. That migration is outside the current gate.

## Verification matrix

| Batch | Command or observation | Expected result |
|---|---|---|
| Profile parsing | `./gradlew :profile-core:test --tests '*ProfileResolverTest'` | Built-in fields are valid and imported/override fields are rejected |
| Module plan | `./gradlew :app:testDebugUnitTest --tests '*RootLoadPlanResolverTest'` | Candidates, duplicate selectors, boolean defaults, and invalid fields behave as specified |
| Editing isolation | `./gradlew :app:testDebugUnitTest --tests '*KernelModuleIsolationTest'` | Editing, saving, ordinary export, and user-profile export omit module fields |
| Direct staging | `./gradlew :app:testDebugUnitTest --tests '*KernelModuleStagerTest'` | Size, digest, atomic write, missing asset, and cleanup pass |
| Shizuku staging | `./gradlew :app:testDebugUnitTest --tests '*KernelModuleTransferTest'` | Daemon, metadata, PFD, and shell-owned file agree |
| Manager selection | `./gradlew :app:testDebugUnitTest --tests '*ManagerScannerTest'` | Explicit Manager does not fall back and auto mode preserves stable order |
| Loader capability | `./gradlew :app:testDebugUnitTest --tests '*KernelModuleLoaderCapabilityTest'` | Explicit modules require `--module`, the default path skips the probe, and probe failure is fail-closed |
| Manager authority | `make -C src native-host-tests` and the PICO cold gate | The selected daemon equals the script daemon and the script does not discover another Manager |
| Native CLI | `make -C src native-host-tests` | `--kernel-module` parsing, fd ownership, and error paths pass |
| Native transfer | `make -C src native-host-tests` | Root-owned file, copy, digest, argument, and cleanup pass |
| Victim staging | The post-W2 uid=0 victim runs `mkstemp`, `write`, and `fsync` | File creation and writes succeed while seccomp remains enabled |
| Native build | `ANDROID_NDK_HOME=... make -C src lsprivilege zygote-exec` | Build succeeds with zero warnings |
| Native lint | `make -C src lint-tidy` | Zero findings |
| Attack shape | `python3 tools/cmp_disasm.py <baseline> build/native/lsprivilege` | Allowed relocations only |
| APK build | `./gradlew :app:assembleDebug` | Build succeeds |
| APK contents | `unzip -l` and `sha256sum` on packaged assets | KO, notice, sums, and profile are present with the expected identity |
| Raw asset contract | `unzip -lv`, unpacked digest, and `KernelModuleStagerTest` | KO is `Stored`, source and unpacked bytes match, and streaming enforces the declared size |
| Installed combination | Install the paired Manager, paired daemon, and LSPrivilege APK on PICO | Combination matches the gate record |
| Paired build | Inspect the build record, KO pin, and Manager certificate | Source, UAPI, certificate size and digest, headers, config, and toolchain agree |
| Manager recognition | Query `GET_MANAGER_APPID` read-only and read the `MANAGER` flag from the Manager process | The package UID is returned and the Manager identity flag is set |
| UAPI | Compare `ksud --version` with `ksud debug info` | Daemon UAPI equals kernel UAPI |
| Cold device gate | Cold boot, open LSPrivilege, press Run once | W1/W2, Zygote, root-owned module, late-load, and root succeed |
| Direct/Shizuku consistency | Execute both paths separately | Daemon, loader, candidate, KO digest, and result agree |
| Fallback check | Use a GKI profile with no candidates and fallback `true` | The loader default path runs without a module argument |
| Denied fallback | Use a profile with no candidates and fallback `false` | Execution stops before W1 with a no-candidate error |
| Corrupt candidate | Use a wrong size or SHA-256 | Attack does not start and no default-module fallback occurs |
| Explicit Manager failure | Select a Manager without a daemon or candidate | No other Manager is attempted |
| Transport failure | Simulate PFD, staging, copy, or digest failure | No late-load occurs and no temporary file remains |
| Script length | Record generated root-script bytes | Below the buffer limit with explicit headroom |
| Stability | Repeat the cold gate twice | No panic, no unexpected reboot, SELinux returns to Enforcing |

The final gate must verify that the root-script log uses the root-owned temporary module path, that the Manager-sibling module path is absent, and that APK, KO, daemon, Manager certificate, and toolchain identities are recorded. It must also confirm that the Manager appid equals the package UID, the Manager process receives the `MANAGER` flag, and kernel and daemon UAPI versions match. The Manager certificate is build and gate evidence only and is not a profile or runtime validation item.

## Explicit preservation

- Preserve the generic Zygote handoff from PR #1054.
- Preserve the PICO profile geometry and select-stack route.
- Preserve W1/W2 behavior, waiter ownership, cleanup order, and route lifecycle.
- Preserve Manager scanning and the default KMI path for non-PICO releases.
- Preserve existing APatch behavior.
- Preserve KernelSU source and carrier APKs outside this repository.
- Preserve the PRIV1 wire and native profile structure.
- Preserve support-pack and plugin SDK work for a separate design batch.

## Progress

- [x] Rebuild the paired Manager, daemon, and KO from one source baseline and record certificate identity, UAPI, patch, and toolchain.
- [x] Add module provenance, license notice, and digest.
- [x] Add profile-core structural validation and imported/override rejection.
- [x] Add projection stripping and invalid-path array protection.
- [x] Add the typed BuiltinProfileCatalog module plan, APK asset verification, and app-private staging.
- [x] Open KO assets with `ACCESS_STREAMING`, package `.ko` entries without
  compression, and verify the unpacked APK bytes.
- [x] Add native staged-file consumption; the direct/Zygote path passed the PICO cold-boot gate.
- [x] Connect the shared resolution result for direct and Shizuku execution.
- [x] Centralize implemented loader IDs and co-resolve Manager, daemon, loader, and candidate through `RootLoadPlan`.
- [x] Verify before W1 that the explicit loader advertises
  `late-load --module`; the default loader path skips the probe.
- [x] Make a Kotlin-selected daemon authoritative in the root script and keep
  Manager discovery only for the no-selection path.
- [x] Connect the CLI, fd, root-owned temporary file, and root script.
- [x] Run host, targeted Kotlin, build, lint, and APK checks and manually verify equivalent attack-function relocations.
- [x] Run two PICO cold-boot one-tap gates and negative gates.
- [x] Produce the installable debug fork APK and checksum.
- [x] Complete the final cold-boot gate with the current APK.
- [x] Complete CR R1-R7: one direct/Shizuku run gate, private `0700`
  staging, POSIX shell quoting, Manager daemon directory binding,
  fail-closed runtime candidate validation, root temporary-module cleanup,
  first-field digest extraction, and override reset.
- [x] Pass a cold-boot gate with CR-hardened APK
  `c5964380ece964b3404ee3d8907d1bd6c7de517ad688fac58b889133b6437031`
  and verify removal of a root-owned stale module created before reboot.
- [x] Pass the clean signed release gate from `4d07d2fa`, including exact
  execute activation, recommendation propagation into the native profile,
  module staging and late-load, stale-file cleanup, and invalid-override
  recovery.
- [x] Add the firmware-specific KernelPatch `0.14.0` KO for the `apatch`
  candidate, with full source, build-input, license, and checksum notices.
- [x] Validate APatch official Manager `11307`, custom KO loading,
  AndroidPatch installation, and cold-boot persistence on PICO.
- [x] Pass the final signed release cold-boot gate with the two-loader profile
  and the KernelPatch asset packaged in the APK.

The B3b direct/Zygote gate used APK SHA-256
`5d3c20ab1651fcaa6bdc88d20bbcbcc842ef3f908d5582cb583b22f77d153802`
and cold-boot ID `11096ce3-ef4b-403d-a653-7fb8268ecd2f`. The root script
loaded the W2 victim's `/data/local/tmp/.lsprivilege_module.*` file,
`late-load exit=0`, `kernelsu` reached Live, `su` worked, and SELinux returned
to `Enforcing`. The separate I4 gates then exercised Shizuku AIDL/PFD
transport.

The I4 Shizuku gates used APK SHA-256
`6467e51865306125d57f97cae988176ec49a70de144ea23ec24a26a7c71d7017`
and cold-boot IDs `502bec03-60c9-44f4-b236-a481958d8514` and
`c4663c2b-9497-414b-b327-3df16471154f`. The App sent the KO through AIDL
transaction 4 as a `ParcelFileDescriptor`. The UserService created a
shell-owned `0600` staging file, native ran with
`Seccomp=0 Seccomp_filters=0`, W2 created the root-owned temporary KO, and
`ksud late-load --module` exited 0. KernelSU reached Live, `su` worked,
SELinux returned to `Enforcing`, and both staging files were removed.

The negative gate kept the module asset at 422,208 bytes and declared
422,209 bytes at the PFD boundary. UserService returned
`kernel module size mismatch` before native execution. The active runtime
directory remained empty, no root script or KSU log appeared, KernelSU
stayed Live, and the boot ID did not change.

The I1 multi-loader gate used a validation profile with APatch first and
KernelSU second. With only the KernelSU Manager installed, LSPrivilege
selected the KernelSU daemon and asset, then completed a full cold-boot root
run. An APatch-only negative profile failed before native execution with no
new KSU log. The final release cold boot used APK SHA-256
`1c054e7e79397031f9334a8c0231d3fe9a447c4bdfb3f6826c0f3ba8c8e57315`
and boot ID `1905af99-a89b-4b71-99ce-6b46058dc897`.

The I2 negative gate used clean upstream
`ksud 3.3.1-68-g3435170b`. Its help has no `--module`, so the App stopped
before native and W1 with
`ksud does not support late-load --module`. The native log stayed empty and
the KSU log count remained 38. After restoring paired
`ksud 3.3.1-70-g24d0b541`, a new cold boot recorded a successful capability
probe and completed the full root flow. The positive boot ID is
`ef51ce41-85ae-43a4-a899-0f0bf4fc6796`; the APK SHA-256 is
`09a015140eba01ad96b4f3c8a819cdb468775511b6768f1ec49103b97fb3996c`.

The I3 cold gate used APK SHA-256
`1b6b64d1d354354c2aae40684443f63ed50b759cfebde519268173c12b7ccd11`
and boot ID `11a4d6c8-79fe-4d5f-a6d8-b65a2fc4658b`. The App selected
`me.weishu.kernelsu` and its `libksud.so`. The root script recorded
`manager source=selected` with the same absolute path and `mod=kernelsu`.
There was no `manager source=discovered` record. W1/W2, Zygote handoff,
root-owned KO staging, `late-load --module`, uid 0, and SELinux recovery all
passed.

The I5 gate used APK SHA-256
`5d3bdc0a0311775af1258dbf75bfcf80f1057a83a3ab631457eaeb85d3464664`.
An initial cold run reused an existing app-private staging file and was
discarded as I5 evidence. After clearing that cache, the final cold boot
recorded `kernel module asset verified and staged` and produced a
422,208-byte `0600` file with the expected digest. The final boot ID is
`169e78c3-87f5-496d-bdbb-dec191892ea7`. W1/W2, Zygote handoff,
`late-load --module`, uid 0, SELinux recovery, and the empty pstore check all
passed.

The 2026-12-12 CR-hardening gate used APK SHA-256
`c5964380ece964b3404ee3d8907d1bd6c7de517ad688fac58b889133b6437031`
and cold-boot ID `5d3093ea-4b6b-44f3-8073-44f2d135e5b5`. The current code
adds a shared direct/Shizuku run gate, private `0700` staging with stale-temp
cleanup, POSIX shell quoting, Manager daemon directory binding, complete
runtime candidate validation, root temporary-module cleanup, portable digest
extraction, and an override-reset recovery path. The one-tap run completed
W1/W2, Zygote handoff, root-owned KO loading, and SELinux restoration. A
root-owned stale module created before reboot was removed, no temporary module
remained, and the boot ID did not change.

A second cold boot with the same APK passed on 2026-12-14 with boot ID
`d5afc4f5-d269-4913-ad77-38ac6613b7eb`. W1/W2, Zygote handoff, the
root-owned KO, `late-load --module`, uid 0, SELinux restoration, and the empty
pstore check passed again. The pre-reboot `.lsprivilege_module.repeat-stale`
file and the run's temporary KO were both removed. The first trigger attempt
was excluded because the old harness's substring selector toggled the
`通过 Shizuku 执行` row; the accepted run used an exact `^执行$` match after
another cold boot.

Earlier 2026-12-14 release validation exposed that a recommended Zygote
toggle was displayed but not propagated to the native document, so native
attempted W3 and the root shell died with `SIGSYS`. It also exposed that an
invalid built-in-only sparse override made the editor unreachable, including
its reset button. The fixes apply the same explicit-or-recommended toggle
resolution to the UI and native patch, and expose `Reset overrides` directly
on the parameter screen whenever the execution profile is invalid.

The fixes were committed as `3da59d0c` and `4d07d2f`, and the clean
`LSPrivilege-v1.2(627)-arm64-v8a-release.apk` was built from `4d07d2fa` with
SHA-256
`c29bf76aefec1ef5a10a7e79add7e2b30a3cfc384380cc1a9e4949f0235b08a6`.
On cold-boot ID `e34c620c-f99f-4b20-ae00-be919d942dba`, W1 and W2 both
reported `clean=1/1`, W3 was skipped, the Zygote helper submitted
`zygote child=12696 exec submitted`, the root script reported
`Seccomp: 0`, `late-load --module` exited 0, `su` returned uid 0, SELinux
returned to `Enforcing`, and pstore was empty. The pre-reboot
`.lsprivilege_module.release627-stale` placeholder and the run's temporary KO
were removed. The invalid-override negative gate and UI recovery also passed on
627; the injected preference was removed, the app was cold-launched again, and
`PicoVerify` confirmed `受支持`, `配置已就绪`, and `执行`.

The tested artifact is the versionCode 627 build from clean `4d07d2fa`. The
docs-only commit that records this gate adds no code changes and does not
rebuild or replace the tested APK.
