# PICO-FINAL-01 device gate: current APK cold-boot regression, PASS

Working tree on `codex/pico-4-ultra-cn`, based on `adfd2d84`.

The later CR-hardened APK is covered by
`PICO-CR-01-20261212-cn-ab176-pass.md`. This record remains the
2026-12-11 pre-CR baseline.

## Scope

This gate verifies the current PICO 4 Ultra China APK from a clean cold boot.
The run starts without KernelSU or `su`, uses the built-in PICO profile and
firmware-specific KO, performs one direct execution, and restores SELinux after
loading KernelSU.

## Device and artifacts

- PICO 4 Ultra China, PICO OS `5.15.8.U`, Android 14.
- Kernel `5.10.198-perf-g49587cd7a509-ab176`.
- Fingerprint
  `Pico/sparrow/sparrow:14/UKQ1.240321.001/1791402274:user/dev-keys`.
- Final cold-boot ID `d0a9e2c8-b8e4-4484-9b8c-e9914a6cd871`.
- Debug APK `LSPrivilege-v1.2(616)-arm64-v8a-debug.apk`, SHA-256
  `1d84326739d35173da5278d9f5fdc0f847ba0a0cf7f8d6dfc061b9bb46e488e1`,
  size 22,546,072 bytes.
- The APK pulled from the installed package has the same SHA-256 and size.
- Bundled KO SHA-256
  `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`,
  size 422,208 bytes.
- Manager `me.weishu.kernelsu`, package UID 10137, versionCode 32750,
  versionName `v3.3.1-70-g24d0b541`.
- `ksud`: `3.3.1-70-g24d0b541 (uapi: 6)`, `uapi_version: 6`,
  `lkm: true`, `late_load: true`.

Before the accepted run:

- KernelSU was absent from `/proc/modules`.
- `/system/bin/su` was absent.
- SELinux was `Enforcing`.
- The app-private KO staging directory was empty.
- The native log was absent.
- The App preferences selected direct Zygote execution, with Shizuku disabled.

## Rejected first attempt

The first cold boot used the existing `PicoRunOnce` UI harness. That harness
reported a successful accessibility click and then issued a coordinate click
as a fallback. Both actions were recorded. The interrupted run left one KO
temporary file and one metadata temporary file, so it did not prove the
single-action path.

The boot ID changed from `5159db3d-5d31-4634-8ed7-88ddaa71247b` to
`ad083599-1c23-4a26-94cd-2f2f8b9624c5`, and KernelSU was not loaded. This
attempt is excluded from the pass result because it did not model one user
action.

The single-click `PicoTapExecute2` harness was used for the accepted run. It
activates the clickable parent once and only falls back to coordinates when
the parent click fails.

After the rejected run, a root-owned temporary KO
`/data/local/tmp/.lsprivilege_module.senziW` still existed. It was manually
removed with `su -c 'rm -f /data/local/tmp/.lsprivilege_module.senziW'`.
`attempt2-final-cleanup-state.txt` then recorded zero remaining root temporary
modules. The accepted run's own temporary module was removed by the generated
EXIT trap.

## Result

The accepted cold boot used boot ID
`d0a9e2c8-b8e4-4484-9b8c-e9914a6cd871`.

The App showed `受支持` and `配置已就绪`. One execute action produced:

- Fresh APK asset validation and one final app-private staging file.
- Staged KO size 422,208 bytes, mode `0600`, with the expected SHA-256.
- Two successful `select_stack` writes with `route_done status=0 clean=1/1`.
- `child is root!`.
- `zygote handoff selected; skipping W3`.
- A single root-owned temporary KO at
  `/data/local/tmp/.lsprivilege_module.meV8Kq`.
- `zygote child=18237 exec submitted`.

The root script ran with uid 0 and reported:

```text
seccomp=Seccomp: 0 Seccomp_filters: 0
module source=victim path=/data/local/tmp/.lsprivilege_module.meV8Kq
manager source=selected
late-load --module /data/local/tmp/.lsprivilege_module.meV8Kq
late-load exit=0
KernelSU module loaded
```

Final state:

- `/proc/modules` lists `kernelsu ... Live`.
- `su -c id` returns uid 0 with `u:r:ksu:s0`.
- SELinux is `Enforcing`.
- The boot ID is unchanged.
- `/sys/fs/pstore` contains no files.
- The selected root temporary KO has been deleted.
- KernelSU recognizes `is_manager: 1` and crowns UID 10137.
- Dmesg contains no kernel panic, Oops, BUG, internal error, or invalid kernel
  access.

## Evidence

Full raw evidence remains in private local artifact storage:

`$HOME/.codex/artifacts/lsprivilege-final-coldboot-20261211`

Primary files:

- `installed-vs-built.sha256.txt`
- `attempt2-ui-verify.log`
- `attempt2-run-trigger.log`
- `attempt2-load-poll.txt`
- `attempt2-native.log`
- `attempt2-ksu.log`
- `attempt2-logcat.txt`
- `attempt2-staging.txt`
- `attempt2-poststate.txt`
- `attempt2-manager-ksud.txt`
- `attempt2-manager-recognition.txt`
- `attempt2-kernel-faults.txt`
- `attempt2-stability.txt`
- `SHA256SUMS`

`SHA256SUMS` SHA-256:
`92ef468b28d8d75c74625570ce5e60a12ff88b6b7e22990d1f6836c7db99678e`.

Raw logcat and UI captures were not copied into the repository. Device serials,
UI dumps, and unrelated user content are omitted. Device model, firmware,
kernel, package UIDs, SELinux/seccomp state, handoff evidence, Manager identity,
module sizes, and public SHA-256 values are retained.

## Redaction

Repository copies were sanitized before archival. Device serial numbers, email
addresses, network addresses, and local user paths are replaced with stable
placeholders. Raw full-system logcat or dmesg captures, where present, were
reduced to LSPrivilege, Zygote, KernelSU, module-loading, SELinux, seccomp, and
fault-related context. Unredacted source captures remain in private artifact
storage. Device model, firmware/build, kernel release, package UIDs,
SELinux/seccomp state, handoff result, module size, and public SHA-256 values
remain available for review.
