# PICO-CR-01 device gate: CR-hardened APK cold boot, PASS

Working tree on `codex/pico-4-ultra-cn`, based on `adfd2d84`, with the
uncommitted PICO and CR-hardening changes. Nothing was committed or pushed.

## Scope

This gate covers the MiniMax-M4 review fixes R1-R7 and the current PICO
one-tap path. It checks direct execution, Zygote handoff, APK module staging,
the root-owned module boundary, `late-load --module`, KernelSU manager
recognition, SELinux restoration, and stale-module cleanup.

R1-R7 were reviewed and implemented as one hardening batch. Individual
changes have unit or negative assertions, while the device evidence is one
integrated cold-boot gate rather than seven separate APK gates.

## Static gates

- `make -C src native-host-tests host-attack-dataflow-test` passed.
- `./gradlew :profile-core:test --rerun-tasks --no-daemon` passed.
- The App test set wired in `.github/workflows/build.yml` passed.
- The full App suite reported `144 tests completed, 2 failed`.
- A detached clean `adfd2d84` worktree reproduced the same failures. Its
  targeted run reported `2 tests completed, 2 failed` for
  `ExporterAgreementTest` and `ProfileMigrationEquivalenceTest`.
- `ANDROID_NDK_HOME=... make -C src lsprivilege zygote-exec lint-tidy`
  passed.
- `./gradlew exportKernelProfiles --rerun-tasks :app:assembleDebug --no-daemon`
  passed and exported 84 profile binaries.
- `git diff --check` passed.

The disassembly comparator kept all six attack functions at the same
instruction counts. Five functions had only the already reviewed symbol and
constant-pool address annotations. `run_main_route_threads` also changed two
page-relative loads from `[x8]` to `[x8,#0x8f8]`. Both load the same
`g_exploit_session+0x610` field. The baseline target was page-aligned at
`0x6c000`; the CR-hardened target is `0x6e8f8`. The field offset did not
change. The final device run exercised both W1/W2 routes and the handoff
without a panic.

## APK and assets

- APK `LSPrivilege-v1.2(616)-arm64-v8a-debug.apk`
- APK SHA-256
  `c5964380ece964b3404ee3d8907d1bd6c7de517ad688fac58b889133b6437031`
- Installed base APK SHA-256, read back from the device
  `c5964380ece964b3404ee3d8907d1bd6c7de517ad688fac58b889133b6437031`
- KO SHA-256
  `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`
- KO size `422208` bytes, packaged as a `Stored` APK entry
- PICO profile SHA-256
  `23352d037648da85c1d3797ec0c483e36398e2b4a2b1e37e8f86278592742463`
- `liblsprivilege.so` and `libzygote_exec.so` are both packaged

## Device and cold-boot prestate

- PICO 4 Ultra China, PICO OS `5.15.8.U`, Android 14
- Kernel `5.10.198-perf-g49587cd7a509-ab176`
- Fingerprint
  `Pico/sparrow/sparrow:14/UKQ1.240321.001/1791402274:user/dev-keys`
- Pre-reboot boot ID `d0a9e2c8-b8e4-4484-9b8c-e9914a6cd871`
- Cold-boot ID `5d3093ea-4b6b-44f3-8073-44f2d135e5b5`
- KernelSU absent from `/proc/modules`
- `/system/bin/su` absent
- SELinux `Enforcing`
- A root-owned `0600` file
  `/data/local/tmp/.lsprivilege_module.stale-check` was created before reboot
  to exercise stale-module cleanup
- App preferences selected the direct Zygote path with Shizuku disabled

## UI and run

- `PicoVerify` observed `受支持` and `配置已就绪`.
- The unique execute action was present.
- `PicoTapExecute2` triggered one accessibility click only.

The native log recorded:

```text
startup limits ... Seccomp=2 Seccomp_filters=1
route_done status=0 clean=1/1 step=0 errno=0 calls=1 success=1
route_done status=0 clean=1/1 step=0 errno=0 calls=1 success=1
child is root!
zygote handoff selected; skipping W3
handoff: kernel module temp=/data/local/tmp/.lsprivilege_module.0bvG5i ...
zygote child=12927 exec submitted
```

The generated root script was 7,876 bytes. It ran as uid 0 and recorded:

```text
seccomp=Seccomp: 0 Seccomp_filters: 0
module source=victim path=/data/local/tmp/.lsprivilege_module.0bvG5i
manager source=selected ... mod=kernelsu
late-load --module /data/local/tmp/.lsprivilege_module.0bvG5i
late-load exit=0
KernelSU module loaded
```

## Final state

- `/proc/modules` lists `kernelsu ... Live`.
- `su -c id` returns uid 0 with `u:r:ksu:s0`.
- SELinux is `Enforcing`.
- The cold-boot ID is unchanged.
- `/sys/fs/pstore` contains no files.
- The pre-reboot stale module is gone.
- The current root-owned temporary module is gone.
- The app-private staging directory is mode `0700`, with one
  `0600` KO and one metadata file and no `.tmp` file.
- Manager package UID is 10137.
- Dmesg records `is_manager: 1` and `Crowning manager: uid=10137`.
- `ksud` reports `3.3.1-70-g24d0b541 (uapi: 6)`, `uapi_version: 6`,
  `lkm: true`, and `late_load: true`.
- No runtime kernel panic, Oops, BUG, internal error, or invalid kernel
  access was found.

## Repeated cold-boot stability gate

A second cold boot was run on 2026-12-14 with the same installed APK. Its
cold-boot ID is `d5afc4f5-d269-4913-ad77-38ac6613b7eb`. KernelSU and `/su`
were absent before the run, SELinux was `Enforcing`, and a separate
root-owned `0600` stale module,
`/data/local/tmp/.lsprivilege_module.repeat-stale`, was created before
reboot.

The first trigger attempt on the second run was rejected: the existing
`PicoTapExecute2` selector uses substring matching for `执行`, so it also
matched `通过 Shizuku 执行` and toggled that row instead of the unique
execute button. The rejected attempt boot ID was
`d2262aa5-7015-4332-9df3-4d2cb1dab8fc`, and it produced no new native or KSU
log. The device was rebooted again before the accepted attempt.

The accepted attempt used a temporary `PicoTapExecuteExact` harness with
`textMatches("^执行$")`. It matched the execute label at
`[779,842][821,869]`, whose clickable parent was
`[300,826][1300,886]`. One activation produced:

```text
startup limits ... Seccomp=2 Seccomp_filters=1
route_done status=0 clean=1/1 step=0 errno=0 calls=1 success=1
route_done status=0 clean=1/1 step=0 errno=0 calls=1 success=1
child is root!
zygote handoff selected; skipping W3
handoff: kernel module temp=/data/local/tmp/.lsprivilege_module.LDpye3 ...
zygote child=12978 exec submitted
```

The root script recorded:

```text
seccomp=Seccomp: 0 Seccomp_filters: 0
module source=victim path=/data/local/tmp/.lsprivilege_module.LDpye3
manager source=selected ... mod=kernelsu
late-load --module /data/local/tmp/.lsprivilege_module.LDpye3
late-load exit=0
KernelSU module loaded
```

Final state:

- `/proc/modules` lists `kernelsu ... Live`.
- `su -c id` returns uid 0 with `u:r:ksu:s0`.
- SELinux is `Enforcing`.
- The second cold-boot ID is unchanged.
- `/sys/fs/pstore` contains no files.
- Both the pre-reboot `repeat-stale` module and `.LDpye3` are gone.
- App-private staging remains `0700`, with one `0600` KO and metadata file.
- Installed APK SHA-256 is still
  `c5964380ece964b3404ee3d8907d1bd6c7de517ad688fac58b889133b6437031`.

Repeat-gate raw evidence:

`$HOME/.codex/artifacts/lsprivilege-cr-repeat2-gate-20261214`

## Evidence

Full raw evidence remains in local artifact storage:

`$HOME/.codex/artifacts/lsprivilege-cr-final-gate-20261212`

Key files include:

- `prestate.txt`
- `cold-prestate.txt`
- `ui-verify.log`
- `run-trigger.txt`
- `native.log`
- `ksu.log`
- `run-state.json`
- `final-root-state.txt`
- `staging-state.txt`
- `installed-apk.sha256.txt`
- `cmp-disasm.txt`
- `disasm-address-equivalence.txt`
- `dmesg.txt`
- `cold.logcat.txt`
- `SHA256SUMS`

Raw logs were not copied into the repository. Device serials and unrelated
user content are omitted. Device model, firmware, kernel, package UIDs,
SELinux/seccomp state, handoff evidence, Manager identity, module sizes, and
public SHA-256 values are retained.

## Redaction

Repository copies were sanitized before archival. Device serial numbers, email
addresses, network addresses, and local user paths are replaced with stable
placeholders. Raw full-system logcat or dmesg captures, where present, were
reduced to LSPrivilege, Zygote, KernelSU, module-loading, SELinux, seccomp, and
fault-related context. Unredacted source captures remain in private artifact
storage. Device model, firmware/build, kernel release, package UIDs,
SELinux/seccomp state, handoff result, module size, and public SHA-256 values
remain available for review.
