# PICO-ZYGOTE-01 device gate: China PICO 4 Ultra (select_stack), PASS

Commit `b53befb` (`docs: record final zygote device gates`), with the PICO
integration changes in the working tree.

This gate predates profile-selected module staging and used the Manager-sibling
KO. The Zygote evidence remains valid. The later
[PICO-KERNEL-MODULES-01 gate](PICO-KERNEL-MODULES-01-20261211-cn-ab176-pass.md)
supersedes only the module-source portion by loading a root-owned victim copy
of the bundled KO.

## Device and entry point

- PICO 4 Ultra China, PICO OS `5.15.8.U`, Android 14.
- Kernel `5.10.198-perf-g49587cd7a509-ab176`.
- Fingerprint
  `Pico/sparrow/sparrow:14/UKQ1.240321.001/1791402274:user/dev-keys`.
- Entry point: direct App process, `uid=10126`, SELinux context
  `u:r:untrusted_app:s0:c126,c256,c512,c768`.
- Startup limits: `Seccomp=2`, `Seccomp_filters=1`.
- CPU preference: `main=0`, `consumer=1`; both runs resolved to the current
  top-app cpuset as `main=3`, `consumer=4`.
- Route: `select_stack`, `waiter_shift=-1`, `compact_waiter=1`,
  `waiter_prio_off=0x40`.
- APK version `1.2` (`versionCode=613`), SHA-256
  `fa0e0f3f6abe0dcb7ab6ed92cad6cb8f588fd3af4489f167c4dadd61578ce947`.
- KernelSU was not loaded before either run and `su` was unavailable.

## Result

Run count: 2. Run 1 completed from a clean running system. Run 2 followed a
full reboot and completed with `boot_ms=34188`.

Both runs recorded:

- Two `route_done status=0 clean=1/1 step=0 errno=0 calls=1 success=1`.
- `child is root!`.
- `zygote handoff selected; skipping W3`.
- `handoff: zygote helper path=.../lib/arm64/libzygote_exec.so`.
- `zygote child=<pid> exec submitted`.
- `KernelSU ready`.
- W1a/W1b/W2a/W2b completed and W3a/W3b/W3c remained `not_start`.

The root-script log reports `Seccomp: 0`, `Seccomp_filters: 0`, the
manager-sibling `libksud_module.so`, and:

```text
late-load --module .../libksud_module.so
late-load exit=0
KernelSU module loaded
```

After the cold run, `/proc/modules` lists `kernelsu`, `su -c id` returns uid 0,
SELinux is `Enforcing`, `sys.boot_completed=1`, `/sys/fs/pstore` is empty, and
the decreasing ADB connection remained online. No panic or reboot occurred
during either run.

The PICO virtual display can sleep while the device is not being worn. The
gate harness therefore used UiAutomator to scroll and activate **Run** after
keeping the headset display awake. The cold run UI action reported a false
click return while the press transition started the execution. Native W1 logs
and the final root artifact independently confirm the run.

## Logs

- [Run 1 native log](PICO-ZYGOTE-01-20261203-warm.native.log)
- [Run 1 root-script log](PICO-ZYGOTE-01-20261203-warm.ksu.log)
- [Run 1 run state](PICO-ZYGOTE-01-20261203-warm.state.json)
- [Run 2 cold-boot native log](PICO-ZYGOTE-01-20261203-cold.native.log)
- [Run 2 cold-boot root-script log](PICO-ZYGOTE-01-20261203-cold.ksu.log)
- [Run 2 cold-boot run state](PICO-ZYGOTE-01-20261203-cold.state.json)
- [Run 2 filtered logcat](PICO-ZYGOTE-01-20261203-cold.logcat.log)
- [Run 2 iomem cache](PICO-ZYGOTE-01-20261203-cold.iomem.txt)

## Change description

The profile adds the flat 5.10 waiter contract, resolves CPU preferences
against the current cpuset, recommends Zygote, disables W3, and prefers the
KernelSU manager-sibling module through `ksud late-load --module`. The select
route writes the flat priority word at waiter offset `0x40` and uses the
separate tree/PI entry words required for zero and one-child erase layouts.

`tools/cmp_disasm.py` reports `RESULT: PASS` against the generic zygote base.
All six attack functions retain their instruction counts. Remaining differences
are reviewed symbol/constant-pool relocations only.

## Redaction

Repository copies were sanitized before archival. Device serial numbers, email
addresses, network addresses, and local user paths are replaced with stable
placeholders. Raw full-system logcat or dmesg captures, where present, were
reduced to LSPrivilege, Zygote, KernelSU, module-loading, SELinux, seccomp, and
fault-related context. Unredacted source captures remain in private artifact
storage. Device model, firmware/build, kernel release, package UIDs,
SELinux/seccomp state, handoff result, module size, and public SHA-256 values
remain available for review.
