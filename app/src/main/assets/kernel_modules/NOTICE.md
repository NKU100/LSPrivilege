# Bundled KernelSU module notice

This directory contains a firmware-specific KernelSU loadable kernel module for
PICO 4 Ultra China running PICO OS 5.15.8.U.

## Artifact

- File: `kernelsu/android12-5.10-pico-ab176.ko`
- SHA-256: `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`
- Size: `422208` bytes
- Vermagic: `5.10.198-perf-g49587cd7a509-ab176 SMP preempt mod_unload modversions aarch64`

## Source and build inputs

- KernelSU source: `https://github.com/NKU100/KernelSU`
- Upstream project: `https://github.com/tiann/KernelSU`
- Source commit: `24d0b541c6dad8b412ddedc0cea7c7138213cef9`
- PICO firmware: `5.15.8.U`, release `5.10.198-perf-g49587cd7a509-ab176`
- Kernel headers: `kheaders.tar.xz`, SHA-256
  `e882f836d522c3d9c494146e484b914d92cbe4120012e1695d0e7d4490705d57`
- Kernel configuration: `kernel.config.gz`, SHA-256
  `e581591f6bb945b5115ed11381e2643e409ec02e47b217fb4b54f767b8afd97e`
- Compiler: Ubuntu Clang 18.1.3 (`1ubuntu1`)
- Manager certificate pin: DER size `790`, SHA-256
  `483fce18e3981356fe579f2f01ba7ac084239cd2426deafb4859eeca5f88a551`

The module was built from the PICO device's exported kernel headers and
configuration. It is loaded explicitly through `ksud late-load --module`.

## License

KernelSU kernel sources are distributed under GPL-2.0. The module declares
`MODULE_LICENSE("GPL")`. A copy of the KernelSU license is included as
`LICENSE-KERNELSU-GPL-2.0.txt`.

The containing LSPrivilege project is licensed separately under its own
repository license.
