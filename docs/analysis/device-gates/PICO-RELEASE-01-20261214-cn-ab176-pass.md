# PICO-RELEASE-01 device gate: signed release APK, PASS

## Scope

This gate verifies the clean signed, installable LSPrivilege release APK on PICO
4 Ultra China, PICO OS `5.15.8.U`, kernel
`5.10.198-perf-g49587cd7a509-ab176`. It covers profile matching, the
profile-recommended Zygote switch, direct execution, Zygote handoff, APK module
staging, root-owned module transfer, KernelSU late-load, root access, SELinux
restoration, stale temporary-module cleanup, and recovery from an invalid
sparse override.

## Build identity

- Tested code commit: `4d07d2fa7a74ed475df788eeca3fabdc88cd080b` (clean)
- Included fix commits: `3da59d0c` and `4d07d2f`
- APK: `LSPrivilege-v1.2(627)-arm64-v8a-release.apk`
- APK SHA-256:
  `c29bf76aefec1ef5a10a7e79add7e2b30a3cfc384380cc1a9e4949f0235b08a6`
- Installed base APK SHA-256: same as the built APK
- Signer:
  `CN=LSPrivilege PICO Local Release`
- Signer certificate SHA-256:
  `9bda5db9bd7a7353fb8bf8a1e0595e2a390ae6500d93b533f5be33d34108e7e8`
- APK signature scheme: V3
- Embedded KO SHA-256:
  `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`
- Embedded KO size: `422208` bytes

The APK was built from clean code commit `4d07d2fa`. Committing the two fixes
advanced the Git-derived versionCode from 625 to 627. The docs-only commit that
records this gate does not change code; the tested artifact remains the
versionCode 627 build from `4d07d2fa`.

## Findings corrected during the gate

Earlier release testing exposed two defects that previous gates missed because
device preferences explicitly enabled Zygote and the controller reset test
bypassed the UI:

1. `snapshot()` displayed the profile recommendation as enabled, but the global
   runtime switch remained false. Native therefore attempted W3, and its root
   shell inherited seccomp and died with `SIGSYS`.
2. An invalid `kernel_modules` sparse override made `beginEditSession()` fail,
   so the reset button inside the editor was unreachable.

The fixes resolve the recommendation and explicit-preference override through
one helper before patching the native document and show `重置覆盖设置` directly
on the parameter screen whenever the execution profile is invalid. The
recommendation fix is commit `3da59d0c`; the reset fix is commit `4d07d2f`.

## Cold-boot prestate

- Cold-boot ID: `e34c620c-f99f-4b20-ae00-be919d942dba`
- Kernel: `5.10.198-perf-g49587cd7a509-ab176`
- KernelSU absent from `/proc/modules`
- `/system/bin/su` absent
- SELinux `Enforcing`
- Installed package versionCode `627`
- Installed base APK SHA-256 matches the built APK
- UI: `受支持`, `配置已就绪`, and exact `执行` activation available
- Profile CPU pins `main=0 consumer=1` resolved against the current cpuset;
  native ran the main thread on CPU 3 and the consumer thread on CPU 4
- A shell-owned stale placeholder,
  `/data/local/tmp/.lsprivilege_module.release627-stale`, existed before the
  run

## Positive run

One exact `^执行$` accessibility activation started the flow.

Native recorded these key lines:

```text
main thread running on cpu=3
pselect route done calls=1 success=1 status=0 clean=1/1 step=0 errno=0
route_done status=0 clean=1/1 step=0 errno=0 calls=1 success=1
consumer thread running on cpu=4
pselect route done calls=1 success=1 status=0 clean=1/1 step=0 errno=0
route_done status=0 clean=1/1 step=0 errno=0 calls=1 success=1
child is root!
zygote handoff available; W3 will be skipped
zygote handoff selected; skipping W3
zygote child=12696 exec submitted
KernelSU ready
```

The root script recorded:

```text
root script start uid=0 euid=0
seccomp=Seccomp: 0 Seccomp_filters: 0
manager source=selected ... mod=kernelsu
late-load --module /data/local/tmp/.lsprivilege_module.<temp>
late-load exit=0
KernelSU module loaded
```

## Final state

- `kernelsu` is Live in `/proc/modules`
- `su` returns uid 0 with context `u:r:ksu:s0`
- SELinux is `Enforcing`
- Boot ID is unchanged
- `/sys/fs/pstore` is empty
- The pre-run stale placeholder and the current root-owned temporary KO are gone
- App files are owned by UID `10136`
- App staging is mode `0700`
- The staged KO is mode `0600`, size `422208`, with the expected digest
- The staging metadata file is mode `0600`
- KernelSU Manager package UID is `10137`
- Dmesg records matching certificate digests, `is_manager: 1`, and
  `Crowning manager: uid=10137`
- `ksud` is `3.3.1-70-g24d0b541 (uapi: 6)`
- No kernel panic, Oops, BUG, unexpected reboot, logcat `SIGSYS`, or
  `FATAL EXCEPTION` was found

## Invalid-override recovery

An invalid built-in-only override was injected into the release app's private
preferences:

```hocon
"5.10.198-perf-g49587cd7a509-ab176" {
  kernel_modules = []
  fallback_to_loader_default = false
}
```

After restart:

- The main screen showed `需要加载配置` and `加载配置后可继续`; `执行` was
  absent
- `高级选项 -> 参数配置` exposed `未加载配置` and `重置覆盖设置` without
  entering the normal editor
- One exact activation of `重置覆盖设置` recovered the profile
- The parameter screen showed `内置配置：自动匹配（当前设备）`
- The invalid release entry was removed from `debug_profile_overrides`
- Returning to the main screen restored `受支持`, `配置已就绪`, and `执行`

The injected test preference was removed after the gate, the app was
cold-launched again, and `PicoVerify` confirmed `受支持`, `配置已就绪`, and
`执行`.

## Static checks

- Targeted `ToggleSelectionTest`, `NativeProfileDocumentTest`, and
  `ControllerResetOverridesTest`: pass
- `:profile-core:test --rerun-tasks`: pass
- Release APK build from `4d07d2fa`: pass
- Kernel profile export: 84 profiles
- Full App suite: `147 tests completed, 2 failed`
- The two failures are the existing fixture issues
  `ExporterAgreementTest` and `ProfileMigrationEquivalenceTest`
- `git diff --check`: pass

## Evidence

Raw evidence remains in local artifact storage:

`$HOME/.codex/artifacts/lsprivilege-release-final-627-20261214`

No raw log, device serial, account data, or private key is archived in the
repository.
