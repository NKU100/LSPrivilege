[English](pico-bundled-kernel-module-plan.md) | 简体中文

# PICO 4 Ultra 一键 root 内核模块打包计划（2026-12-11）

状态：实现完成。PICO profile 现已同时提供 KernelSU UAPI 6、KernelSU UAPI 7
与 APatch 三个候选。
KernelSU direct/Zygote/Shizuku 路径已于 2026-12-11 完成真机门禁，并在
2026-12-14 完成 signed release 门禁；APatch 候选已于 2026-12-15 通过冷启动
加载、AndroidPatch 安装和重启持久化门禁，并在同日通过 signed release 629
APK 的双 loader 冷启动门禁。2026-12-15 又扩展为分别携带 KernelSU UAPI 6
和 UAPI 7 两个模块。

## 已确认决策

- profile 使用 `kernel_modules` 数组声明 loader 候选。
- 候选是运行时替代项，一次运行最多选择一个候选并加载一个模块。
- KernelSU 候选必须提供正整数 `uapi`，且 `(loader, uapi)` 必须唯一。
  APatch 不使用 UAPI selector，继续保持单候选。
- profile 使用布尔字段 `fallback_to_loader_default` 控制没有匹配候选时是否调用 loader 默认路径。
- 该字段缺省为 `true`，保持 GKI 和现有 profile 的管理器默认行为。
- 候选已经匹配但文件、大小或 SHA-256 无效时必须 fail closed，禁止静默回退。
- PICO profile 声明 KernelSU UAPI 6、KernelSU UAPI 7 与 APatch 三个运行时
  替代候选，一次运行只选择一个匹配候选。
- 自动选择保持 `ManagerScanner` 顺序。同时安装两类 Manager 时默认选择 KernelSU 系候选，用户显式选择 APatch 时才使用 APatch 候选。
- profile 驱动的 `kernelsu` 候选只匹配官方发布包 `me.weishu.kernelsu`。
  KernelSU PR 构建和下游 fork 在允许时走 loader 默认路径。
- APatch 候选通过 `apd late-load --module` 加载固件专用 KernelPatch 模块。APatch Manager、`libapd.so` 和 AndroidPatch 用户态安装仍由用户管理。
- profile 不保存 Manager 包名、Manager 证书或 daemon 摘要。
- 配套组合指 Manager、daemon 和 KO 使用同一源码基线，KO 编译进目标 Manager 的证书大小与摘要，kernel 与 daemon UAPI 一致，并通过 Manager appid 门禁。
- 证书身份只属于 KO 构建和门禁记录，不进入 profile，也不由 LSPrivilege 在运行时预校验。
- 不新增 `LSPRIVILEGE_MODULE_LOADER` 或其他模块配置环境变量。
- loader、daemon 和候选由 Kotlin 在 W1 前完成选择。
- profile 选中显式模块时，Kotlin 还必须在 W1 前验证 loader 的 `late-load --help` 暴露 `--module`。
- direct 与 Shizuku 两条执行路径必须使用同一次解析结果。
- 自动 Manager 选择使用第一个有匹配候选的已安装 daemon。显式选择只检查所选 Manager。
- `kernel_modules` 和 `fallback_to_loader_default` 只属于内置 profile，不进入编辑结果。

## 当前状态与基线

- 分支为 `codex/pico-4-ultra-cn`，基线 HEAD 为 `e696b1fa`。推荐值传播修复
  （`3da59d0c`）和非法 override 恢复修复（`4d07d2f`）已提交，最终 release
  门禁使用干净的 `4d07d2fa` 构建。
- PICO-ZYGOTE-01 已在 PICO OS `5.15.8.U`、内核 `5.10.198-perf-g49587cd7a509-ab176` 上通过两次独立冷启动门禁。
- 当前分支 APK 已包含 PICO profile、`libzygote_exec.so`、固件专用 KO、GPL notice 和摘要。direct/Zygote 路径会从 APK asset 完成选择、校验、staging 和加载。
- PICO profile 设置 `fallback_to_loader_default = false`，匹配候选不会查询 Manager 同目录的 `libksud_module.so`。该文件路径仅保留给没有显式候选的既有默认流程。
- I1 在 W1 前把 Manager、daemon、loader 和候选统一解析为一次 `RootLoadPlan`。I1 门禁 APK SHA-256 为 `1c054e7e79397031f9334a8c0231d3fe9a447c4bdfb3f6826c0f3ba8c8e57315`。
- I2 在 I1 后对显式候选执行只读能力探测。upstream `ksud` 缺 `--module` 时在 native 和 W1 前失败；没有候选的默认 loader 路径不探测。I2 门禁 APK SHA-256 为 `09a015140eba01ad96b4f3c8a819cdb468775511b6768f1ec49103b97fb3996c`。
- I3 让 Kotlin 已选择的 daemon 在 root script 中保持权威。`LSPRIVILEGE_KSUD` 非空时只检查和分类该路径，缺失或不可执行会在任何 Manager 发现前退出。I3 APK SHA-256 为 `1b6b64d1d354354c2aae40684443f63ed50b759cfebde519268173c12b7ccd11`。
- I5 明确二进制打包契约。Kotlin 使用 `AssetManager.ACCESS_STREAMING` 打开 APK asset，`.ko` 条目以未压缩形式打包。I5 APK 中 KO 是 422208 字节的 `Stored` 条目。I5 APK SHA-256 为 `5d3bdc0a0311775af1258dbf75bfcf80f1057a83a3ab631457eaeb85d3464664`。
- 最终 B3b 冷启动门禁的 boot ID 为 `11096ce3-ef4b-403d-a653-7fb8268ecd2f`，`kernelsu` 已加载，`su` 返回 uid 0，SELinux 为 `Enforcing`。
- KernelSU 显式模块 PR #4054 仍为 `OPEN`、`BLOCKED`。当前首发使用配套 Manager、配套 `ksud` 和 PICO KO，不依赖该 PR 已合入。
- UAPI 6 门禁时，内存中和 Manager 内嵌的模块都是 `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`，大小为 422,208 字节，vermagic 为 `5.10.198-perf-g49587cd7a509-ab176 SMP preempt mod_unload modversions aarch64`，kernel version 32750，UAPI 6。
- UAPI 6 门禁使用的 Manager APK 为 `259932519500a7317df7bcece9089f924f39410ee204e6f119e1bbd7307028bf`，版本为 `32750` / `v3.3.1-70-g24d0b541`，package UID 为 10137。其 daemon 为 `62536f2a47b98846c48040632da0571477b3ca220a19f15d671b29242e997345`，UAPI 6。
- 当前 Manager 证书为 `CN=NKU100 KernelSU PICO CN`，DER 大小 `0x316`，摘要 `483fce18e3981356fe579f2f01ba7ac084239cd2426deafb4859eeca5f88a551`。APK 与 KO 已统一到同一证书，内核证书缓冲区无需放宽。
- 2026-12-11 的两轮冷启动门禁均为 `38/38` 通过，记录 `is_manager: 1`、`Crowning manager: uid=10137` 和 `manager_appid=10137`。Manager 身份已被内核识别。
- `0ad81625125530104c8b20ea43328375c95bc7d9f1533e752304a6d71d43fcb8`、`b9a56c49e7e28bec3d603f9437d68873d09870f467ba6bbb86c659939ce40b04` 和 `95962b11aeef4dc8832d777448f86ccfb2369ab9ac7f7499b827113073d96e2e` 是 2026-12-03 的历史组合，不属于当前发布组合。
- 初版 UAPI 6 候选已满足 ab176 布局与 Manager 身份，并作为 APK asset 接入 LSPrivilege。审查发现的问题项均已关闭。
- 最终发布检查 APK `1d84326739d35173da5278d9f5fdc0f847ba0a0cf7f8d6dfc061b9bb46e488e1` 已在 boot ID `d0a9e2c8-b8e4-4484-9b8c-e9914a6cd871` 上完成一次单击冷启动门禁，KernelSU、root、SELinux 和清理状态全部通过。
- 2026-12-12 CR 加固后的 APK SHA-256 为
  `c5964380ece964b3404ee3d8907d1bd6c7de517ad688fac58b889133b6437031`，
  并在 boot ID `5d3093ea-4b6b-44f3-8073-44f2d135e5b5` 上完成一次单击
  冷启动门禁。执行互斥、参数引用、Manager 路径绑定、模块计划 fail
  closed、遗留模块清理、摘要兼容和覆盖恢复路径均已接入。
- 临时预发布 <https://github.com/NKU100/KernelSU/releases/tag/pico-ab176-lateload-20261210> 已更新为 CI 证书版本，三个资产与 `SHA256SUMS` 一致，作为本次打包输入。
- signed release `LSPrivilege-v1.2(627)-arm64-v8a-release.apk` 的 SHA-256 为
  `c29bf76aefec1ef5a10a7e79add7e2b30a3cfc384380cc1a9e4949f0235b08a6`。
  该 APK 在 boot ID `e34c620c-f99f-4b20-ae00-be919d942dba` 上通过推荐值驱动
  Zygote、APK 内 KO staging、KernelSU late-load 和非法 override 恢复门禁。
- PICO profile 现新增 `apatch` 候选，使用
  `kernel_modules/apatch/android12-5.10-pico-ab176.ko`，SHA-256 为
  `9c05d1dc9d7e5a54d7a279a0adfac699029ca2b8692f28ca2783632c6a7666d5`，
  大小为 `178496` 字节。该模块直接由 KernelPatch `0.14.0`
  （`48c21d793958d9f026c85ef815283718fc5cacdd`）使用 PICO `5.15.8.U`
  内核头文件和配置构建。
- 官方 APatch `11307` 自带的 KernelPatch KO 按不同 `task_struct.cred` 偏移
  （`0x780`，PICO 为 `0x880`）构建。APatch Manager 与 `libapd.so` 保持不变，
  由 LSPrivilege 通过官方 `apd late-load --module` 接口提供固件专用 KO。
- APatch `11307`（`me.bmax.apatch`，package UID `10125`）在冷启动上完成自定义
  KO 一键加载，验证 `SUPERCALL_HELLO`、`/system/bin/kp` uid 0、Manager crown
  和 SELinux 恢复。AndroidPatch 通过 Manager 界面安装到 `/data/adb/ap`
  （`apd 11307`，`su_path=/system/bin/su`）并在重启后保留。重启后 LSPrivilege
  再次加载自定义 KO，`/system/bin/su` 返回 uid 0，SELinux 保持 `Enforcing`。
- signed release `LSPrivilege-v1.2(629)-arm64-v8a-release.apk` 的 SHA-256 为
  `8046113ded886267094d0d447f692420778d2fb2d7fb4b8dd36627f700da53a8`。
  该 APK 通过了显式选择 APatch 的干净冷启动门禁（boot ID
  `b5fb9cf6-822d-4790-a85c-f3068dffd322`）和双 Manager 已安装时的自动选择
  冷启动门禁（boot ID `9ac68023-369a-4779-8233-a950ef6f1392`），自动模式
  按 `ManagerScanner` 顺序选择了 KernelSU。
- 双 UAPI 更新把 UAPI 6 asset 重命名为
  `kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko`，并新增
  `kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi7.ko`，SHA-256 为
  `60b1d2f92588560ea47c7d09e55d4ba36279c1c3b5e163e4b98c68579076c227`，
  大小 `447584` 字节。UAPI 7 模块由 KernelSU
  `45deccab55a5658c11156a186b459b1954b2c194` 基于同一套 PICO 内核与
  Manager 证书固定值构建。LSPrivilege 在 W1 前探测 `ksud --version`，选择
  `(uapi: N)` 精确匹配的候选。
  2026-12-15 的两组干净冷启动门禁均通过：UAPI 6 Manager `32750` 选择
  `1b6c1970…`（boot ID `98afd1cc-d1e3-4e23-a05c-a2be911acd3b`），UAPI 7
  Manager `32775` 选择 `60b1d2f9…`（boot ID
  `d57b2417-e9b7-41c3-ac15-4c60d2ef8576`）。两次运行最终均确认 `kernelsu`
  Live、`su` uid 0、SELinux `Enforcing`、pstore 为空且无内核 fault 标记。
  归档记录见
  `docs/analysis/device-gates/PICO-DUAL-UAPI-01-20261215-cn-ab176-pass.md`。
- root script 只在 Kotlin 没有提供 daemon 时执行 Manager 发现。PICO 运行中以选中的 `libksud.so` 为权威，脚本记录 `manager source=selected`，没有进入发现回退。

## 目标与约束

发布路径必须把已测试的 PICO KernelSU 和 KernelPatch 模块打进 LSPrivilege APK。内置 profile 声明按 loader 区分的 APK asset 和模块身份。Kotlin 识别实际安装的管理器，从候选集中选择一个匹配项，校验 APK 资源，并把模块交给 native。

当前 PICO 正常流程必须是一键操作。安装 LSPrivilege APK 和受支持的 root Manager 后，用户打开 LSPrivilege 并点击一次“执行”。流程在 W1 前完成 Manager、daemon、loader 和候选选择，随后完成 W1/W2、Zygote 交接、模块加载和 SELinux 恢复。

模块传输不得假设 root 能读取应用私有路径。direct 和 Shizuku 两条路径都必须先把已校验模块变成 native 可打开的普通文件，再由 root child 在 handoff 窗口内创建 root-owned 临时文件。

没有匹配候选时，GKI 继续使用 Manager 或 loader 的默认模块。只有内置 profile 明确设置 `fallback_to_loader_default = false` 时，缺失候选才会在 W1 前拒绝运行。

## 非目标

- 不打包或替换 KernelSU Manager 应用。
- 不打包第二份 `ksud` daemon。
- 不在 profile 中校验 Manager 包名、证书或 daemon 摘要。
- 不依赖 KernelSU PR #4054 已合入。
- 不打包或替换 APatch Manager、`libapd.so` 或 AndroidPatch 用户态文件。APatch 候选通过已安装 daemon 加载显式构建的 KernelPatch KO。
- 不把 root 改成重启后仍然有效的永久状态。
- 本批次不修改 KernelSU 或其 carrier APK。
- 不把 PICO 资源提交到上游 PR。
- 不实现通用 support-pack 格式。
- 不增加 PICO 国际版固件支持。
- 不提供 `kernel_modules` 或 `fallback_to_loader_default` 的编辑、导入覆盖或普通导出。

## 当前发布组合与 Loader 门禁

PICO 首批要求设备安装配套 KernelSU Manager，并由该 Manager 提供 `ksud`。LSPrivilege 只调用已安装 daemon。

当前设备组合已通过 KernelSU 侧门禁和 LSPrivilege direct/Zygote
一键流程。Shizuku 传输由下面的独立门禁覆盖。

| 项目 | 观察值 | 状态 |
|---|---|---|
| Manager APK | `259932519500a7317df7bcece9089f924f39410ee204e6f119e1bbd7307028bf` | 当前已安装，CI 证书，内核已识别 |
| Manager package/version | `me.weishu.kernelsu`，`32750` / `v3.3.1-70-g24d0b541` | package UID 为 10137 |
| Manager 证书 | 大小 `0x316`，摘要 `483fce18e3981356fe579f2f01ba7ac084239cd2426deafb4859eeca5f88a551` | 与当前 KO 固定值一致 |
| daemon | `62536f2a47b98846c48040632da0571477b3ca220a19f15d671b29242e997345` | UAPI 6 |
| 当前已加载 KO | `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`，422,208 字节 | kernel 32750、UAPI 6，两轮冷启动门禁 38/38 |
| Manager 内嵌 KO | `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`，422,208 字节 | 与当前加载模块一致 |
| 历史组合 | KO `0ad81625…`、daemon `b9a56c49…`、Manager `95962b11…` | 不属于当前组合 |
| LSPrivilege KO 候选 | `1b6c1970366d36cc11b82d0ed19eacccfcf52ebda66c00baabe4ca12e545c35d`，422,208 字节 | direct/Zygote 与 Shizuku 冷启动门禁均已通过 |

### APatch 候选

APatch 路径使用官方 APatch Manager 和其已安装的 `libapd.so`，由 profile
选择固件专用 KernelPatch KO。APatch Manager 与 AndroidPatch 用户态文件不打进
LSPrivilege。

| 项目 | 观察值 | 状态 |
|---|---|---|
| Manager APK | `me.bmax.apatch`，官方 APatch `11307`（`6ccd02f`） | 已安装，package UID `10125` |
| Manager APK SHA-256 | `ebe74d0c404d438bae4a3195708463ec70e9e4e54450b51a991cc9e735e57be5` | 官方 release APK |
| daemon | `libapd.so`，3,557,608 字节，SHA-256 `0dda7b5297cdfdaf99c633fb1968845370b09302d2145bd5bc075e57ea676a63` | 提供 `apd late-load --module` |
| 官方内嵌 KO | 按标准 5.10 GKI 布局构建 | 可加载，但从 `0x780` 读取 `task_struct.cred`，PICO 为 `0x880`，supercall 鉴权失败 |
| LSPrivilege APatch KO | `9c05d1dc9d7e5a54d7a279a0adfac699029ca2b8692f28ca2783632c6a7666d5`，178,496 字节 | KernelPatch `0.14.0` 干净源码、PICO headers/config、Ubuntu Clang 18.1.3 |
| AndroidPatch 用户态 | `/data/adb/apd`、`/data/adb/ap/bin/*`、版本 `11307`、`su_path=/system/bin/su` | 经 Manager 界面安装，重启后保留 |
| 冷启动结果 | `apd late-load --module` 退出码 0、`kernelpatch` Live、`su` uid 0、SELinux `Enforcing` | APatch 验证 APK 与重启持久化门禁均通过 |

最终组合必须来自同一源码基线，并按以下顺序构建。

1. 固定 KernelSU 源码 commit、完整补丁和 UAPI。
2. 构建并签名 Manager 与 daemon。
3. 从最终签名 Manager 提取证书 DER 大小和 SHA-256。
4. 使用 PICO `kheaders.tar.xz` 与 `kernel.config` 构建 KO，并把最终证书大小和摘要传入 `KSU_EXPECTED_SIZE` 与 `KSU_EXPECTED_HASH`。
5. 确认 KO vermagic、kernel UAPI、daemon UAPI 和 Manager 证书固定值一致。
6. 把最终 KO 的 SHA-256 和大小写入 LSPrivilege profile，再构建安装 APK。

Manager package、version、证书和 daemon 摘要只作为构建与门禁证据，不进入 profile，也不参与 LSPrivilege 运行时预校验。模块加载成功仍然不足以证明 Manager 可用。门禁必须确认 Manager appid、Manager 身份标志、UAPI、root 和 SELinux 状态。失败时流程不得回退到默认模块。

应用在 W1 前使用 `ManagerScanner` 确定实际 Manager 和 daemon，再从内置 profile 候选集中选择 loader。

- 用户显式指定 Manager 时，只检查该 Manager。缺少 daemon 或没有匹配候选时直接失败，不回退到其他内置 Manager。
- 用户未指定 Manager 时，沿用 `ManagerScanner` 的稳定顺序，选择第一个与 profile 候选匹配的已安装 Manager。
- loader 缺失、候选 ID 未支持或 `fallback_to_loader_default = false` 且没有匹配候选时，界面显示明确的前置条件错误。
- 未支持的 loader ID 视为非法 profile。
- 选中候选时，`KernelModuleLoaderCapability` 执行 `<daemon> late-load --help`，并要求 help 中存在 `--module` option。探测失败作为前置条件错误处理。

PICO-ONECLICK-01 必须验证同一源码基线构建的 Manager、daemon、PICO KO 和 LSPrivilege APK。Manager 或 daemon 变化后必须重新提取证书身份、重建 KO 并重跑门禁。

## 方案

增加两个只属于内置 profile 的字段。

- `kernel_modules`：loader 候选数组。
- `fallback_to_loader_default`：没有匹配候选时是否调用 loader 默认路径，缺省为 `true`。

Kotlin 在 W1 前生成一次 `RootLoadPlan`。该对象包含已选 daemon、loader ID、候选模块、预期大小和 SHA-256。direct 和 Shizuku 两条路径都消费同一个对象。

选择规则如下。

1. 找到当前 loader 的唯一候选时，校验并准备这一个 KO。
2. 没有匹配候选且 fallback 为 `true` 时，不传显式模块，调用当前 loader 默认路径。
3. 没有匹配候选且 fallback 为 `false` 时，在 W1 前停止。
4. 候选已经匹配但 asset、大小或 SHA-256 无效时，在 W1 前停止，禁止回退。
5. 用户显式指定 Manager 时，不尝试其他 Manager。

当前 `kernelsu` 显式模块路径最终执行 `ksud late-load --module <root-owned-path>`。默认路径继续执行现有 `ksud late-load --kmi <kmi>`。

PICO 发布路径不会查询 Manager 同目录的 `libksud_module.so`。没有声明匹配候选的 profile 仍保留通用默认路径。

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

## 模块传输

direct 路径由 Kotlin 打开 APK asset，流式校验大小和 SHA-256，然后原子写入应用私有 staging 文件，权限设为 `0600`。native 通过新增 CLI 参数接收该路径。

```text
--kernel-module <absolute-staged-path>
```

Shizuku 路径由 App 使用同一次 `RootLoadPlan`，打开 APK asset 并通过 AIDL 传递以下内容。

- 已解析 daemon 路径。
- loader ID、asset 名称、预期大小和 SHA-256。
- 只读 `ParcelFileDescriptor`。

UserService 不再独立扫描 Manager 或解析 profile。它把 PFD 写入 shell-owned staging 文件，校验大小和 SHA-256，再把路径作为同一 CLI 参数传给 native。

native 在 W1 前打开 staging 文件，确认它是普通文件且大小符合声明，并持有只读 fd。该 fd 由进程级运行时对象拥有，只跨越 victim fork 交给 W2 后的 uid=0 victim。

uid=0 victim 在 exec zygote helper 之前执行以下操作。

1. 使用 `mkstemp` 在 `/data/local/tmp` 创建 root-owned 临时文件，权限设为 `0600`。
2. 从已继承 fd 的起始位置复制完整模块并 `fsync`。
3. 把临时路径作为 root script 的第一个参数传给 `/system/bin/sh`。
4. 只有复制和校验准备完成后，才 exec zygote helper。
5. 复制失败时删除临时文件并终止 handoff，不执行默认模块路径。

Zygote helper 在 `zygote64` 中创建的子进程不会继承 LSPrivilege 的 fd。它只接收 root-owned 临时文件路径，并把这个路径传给远程 `execve` 的 root shell。远程执行的 argv 和 env 必须使用固定 scratch 区，并在写入前检查总长度上限。

root script 从 `$1` 读取模块路径，再次校验大小和 SHA-256，然后调用 `ksud late-load --module "$1"`。脚本退出时删除临时文件。`sha256sum` 不可用或校验失败时必须停止。

该设计不要求 root 读取应用私有路径，也不把模块字节嵌入 root script。root script 缓冲区当前为 12,288 字节，实现必须增加脚本长度检查，防止新增参数和校验逻辑触及上限。

## Profile 模块契约

`kernel_modules` 是内置 profile 的 loader 候选数组。`loader` 表示用于候选
匹配的内核模块兼容族，daemon 执行方式单独记录。

最终 profile 块只能在门禁通过后填写。以下是字段形状示意，不是可提交的 profile。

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

`sha256` 和 `size` 必须来自同一个门禁通过的文件。当前 KernelSU 候选为
`1b6c1970…`（422,208 字节，UAPI 6）和 `60b1d2f9…`（447,584 字节，UAPI 7）。
不得填入历史上的 `eb4c4df4…`、`977fdb0e…`、`01d689f2…` 或 `0ad81625…`。

`fallback_to_loader_default` 是严格布尔值，缺省为 `true`。`true` 允许没有匹配候选时调用 loader 默认路径，`false` 要求当前 loader 必须找到候选。该字段只处理“没有候选”，不处理候选校验失败。

`loader` 是可扩展的小写 token，当前实现取值为 `kernelsu` 和 `apatch`。
每个 `kernelsu` 候选必须提供正整数 `uapi`；LSPrivilege 执行
`ksud --version` 并匹配 `(uapi: N)`。`apatch` 不得提供 `uapi`。
`asset` 必须匹配 `kernel_modules/<loader>/[A-Za-z0-9._-]+\.ko`，目录段必须
等于候选的 loader ID，且不得包含路径穿越或符号链接。`sha256` 必须包含
64 个小写十六进制字符。`size` 必须在 1 字节到 8 MiB 之间。

profile 不包含 Manager package、Manager certificate 或 daemon SHA-256。

## 编辑、导入与导出边界

KO 是固件专用运行时组件，不是通用 profile 几何，也不是用户可编辑参数。

- `ProfileResolver.KnownTopLevel` 接受两个字段，使内置 profile 可以通过结构校验。
- `ProfileMerger` 拒绝 imported profile 或 sparse override 中出现的两个字段，不静默忽略，也不允许覆盖内置值。
- `ProfileConfig` 不增加模块字段，避免高级编辑器、编辑会话和保存结果暴露 KO 配置。
- `BuiltinProfileCatalog` 提供独立的类型化 `KernelModulePlan`，供 repository 在 W1 前读取。
- 高级编辑器、save-modified、普通 export 和用户 profile export 不包含两个字段。
- 调试门禁把有效模块计划写入独立 `kernel-module.json`，不把模块字段写回可导入的 `profile.conf`。
- PRIV1 native 文档不增加候选数组。`exportKernelProfiles` 继续只序列化现有数值 profile。

## 模块身份与来源

实现被接受前，模块 notice 和门禁记录必须锁定最终构建身份。现有产物只作为调查证据。

| 产物 | SHA-256 与大小 | 已确认信息 | 状态 |
|---|---|---|---|
| 当前候选 KO | `1b6c1970…5c35d`，422,208 字节 | 源码 `24d0b541`，干净 detached worktree，Ubuntu Clang 18.1.3，ab176 headers/config，kernel 32750、UAPI 6，证书 `483fce18…` | 两轮冷启动门禁 38/38，可进入 LSPrivilege 打包 |
| Manager 内嵌 KO | `1b6c1970…5c35d`，422,208 字节 | 与当前候选 KO 相同 | 与 Manager 一致 |
| 历史配对 KO | `0ad81625…fcb8`，413,336 字节 | 固定 `483fce18…`，对应历史 Manager `95962b11…` 和 daemon `b9a56c49…` | 已被当前候选取代 |
| 官方通用 KO | `11373ebe…6256`，379,016 字节 | Android Clang 12.0.5 `r416183b`，通用 `android12-5.10` KMI | 在 PICO 上进入 syscall tracepoint 初始化后重启 |

最终 KO 的 notice 必须记录以下内容。

- 准确源码 commit、完整补丁和 KernelSU UAPI。
- PICO OS 5.15.8.U 的 `kheaders.tar.xz` 与 `kernel.config`。
- 最终签名 Manager 的证书 DER 大小和 SHA-256。
- `KSU_EXPECTED_SIZE`、`KSU_EXPECTED_HASH`、vermagic 和生成二进制的完整命令。
- 编译器版本、构建容器或主机、链接器和 strip 工具版本。
- APK 内最终文件的 SHA-256 和大小。

本机 Android NDK 包含 Android Clang 14.0.7、19.0.0 和 21.0.0。KernelSU 官方 userspace 构建使用 NDK clang 编译 `ksud` 与 `ksuinit`。官方 LKM 构建使用 `ghcr.io/ylarod/ddk-min` 容器并执行 `CC=clang make`。`android12-5.10` 对应 `clang-r416183b`，官方 v3.3.1 KO 的 `.comment` 确认编译器为 Android Clang 12.0.5。

本机没有 `clang-r416183b`。现有 PICO KO 和 Lima `ksu-ab176` 构建环境使用 Ubuntu Clang 18.1.3。首发建议固定这套已知能生成可加载 ab176 模块的工具链，并记录完整版本和命令。官方 DDK 工具链对照作为独立构建，不阻塞首发门禁。

许可证 notice 不能笼统写“模块许可证 GPL-2.0”。它必须列出仓库根 `LICENSE`、相关源码文件的 SPDX 标识和模块的 `MODULE_LICENSE("GPL")`，并随 APK asset 与发布说明提供对应许可证文本。

## 改动清单

以下路径已经实现模块选择与传输的职责拆分。

- `KernelModuleModels.kt` 保存 `RootLoadPlan`、`KernelModulePlan` 和候选类型，统一 direct 与 Shizuku 的 daemon、loader、asset、大小和摘要。
- `KernelModuleStager.kt` 负责从 APK 打开 asset，流式校验大小和 SHA-256，原子写入 `0600` staging 文件并清理失败结果。
- `kernel_module_transfer.{h,cpp}` 负责 native 持有只读 fd，由 W2 后的 uid=0 victim 在 exec zygote helper 前复制到 root-owned `0600` 临时文件，执行 `fsync`、摘要校验、参数传递和清理。

| 文件 | 改动 | 原因 |
|---|---|---|
| `app/src/main/assets/kernel_profiles/5.10.198-perf-g49587cd7a509-ab176.conf` | 增加内置 `kernel_modules` 和 fallback | 让内置 profile 成为候选选择权威 |
| `app/src/main/assets/kernel_modules/kernelsu/android12-5.10-pico-ab176-uapi6.ko`、`android12-5.10-pico-ab176-uapi7.ko` | 加入 UAPI 6 和 UAPI 7 候选模块 | 去除对 Manager 同目录布局的依赖，并同时支持两代 KernelSU UAPI |
| `app/src/main/assets/kernel_modules/NOTICE.md` | 记录源码、补丁、许可证和工具链 | 满足再分发与可复现要求 |
| `app/src/main/assets/kernel_modules/SHA256SUMS` | 记录 APK 内模块摘要 | 让 APK 检查可机械验证 |
| `profile-core/src/main/kotlin/org/lsposed/lsprivilege/data/profile/ProfileResolver.kt` | 接受并校验两个内置字段 | 避免内置 profile 被当作未知字段拒绝 |
| `profile-core/src/main/kotlin/org/lsposed/lsprivilege/data/profile/KernelModuleLoaders.kt` | 集中定义已实现 loader ID | 保持校验与运行时映射一致 |
| `profile-core/src/main/kotlin/org/lsposed/lsprivilege/data/profile/ProfileMerger.kt` | 拒绝 imported/override 中的模块字段 | 防止用户内容覆盖固件专用模块策略 |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/BuiltinProfileCatalog.kt` | 暴露类型化 `KernelModulePlan` | 保持编辑模型与运行时模块计划分离 |
| `app/src/main/kotlin/org/lsposed/lsprivilege/domain/model/KernelModuleModels.kt` | 新增 `KernelModulePlan` 和候选类型 | 统一 direct 与 Shizuku 的解析结果 |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/KernelModuleStager.kt` | 校验并暂存 direct 模块 | 负责原子写入、摘要和清理 |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/ManagerScanner.kt` | 增加显式 Manager 的严格解析 | 禁止显式选择失败后回退其他 Manager |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/RootLoadPlanResolver.kt` | 统一解析 Manager、daemon、loader 和候选 | 让自动与显式选择结果确定 |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/KernelModuleLoaderCapability.kt` | 在 W1 前探测显式模块选项 | 阻止不配套 daemon 进入攻击流程 |
| `app/src/main/kotlin/org/lsposed/lsprivilege/data/AndroidLSPrivilegeRepository.kt` | 生成共享 `RootLoadPlan` 并传递 CLI 参数 | 让两条执行路径使用同一选择 |
| `app/src/main/aidl/org/lsposed/lsprivilege/shizuku/ILSPrivilegeUserService.aidl` | 传递 daemon、模块元数据和 PFD | 避免 UserService 独立解析 |
| `app/src/main/kotlin/org/lsposed/lsprivilege/shizuku/ShizukuExploitRunner.kt` | 传递 App 已解析的计划和 PFD | 保持 direct/Shizuku 一致 |
| `app/src/main/kotlin/org/lsposed/lsprivilege/shizuku/LSPrivilegeUserService.kt` | 暂存 shell-owned 模块并启动 native | 让 shell 路径不读取应用私有文件 |
| `src/core/main.cpp` | 增加 `--kernel-module <path>` | 不新增模块环境变量 |
| `src/core/session/runtime_config.{h,cpp}` | 持有 CLI 提供的模块路径和只读 fd | 把模块作为进程输入管理 |
| `src/core/session/kernel_module_transfer.{h,cpp}` | 校验、复制和清理 root-owned 临时模块 | 避免 root 读取应用私有路径 |
| `src/core/session/victim_process.cpp` | W2 后的 uid=0 victim 复制模块并传递脚本参数 | 在 exec zygote helper 前准备 root-owned 文件 |
| `src/core/session/ptrace_zygote_exec.c` | 验证新增远程 exec 参数 | 保持 Zygote handoff 参数一致 |
| `src/core/attack/ops.cpp` | 从 `$1` 读取模块、校验、加载和清理 | 移除 Manager 同目录模块探测 |
| `src/core/tests/kernel_module_transfer_test.cpp` | 测试 fd、复制、摘要和清理 | 锁定 native 传输契约 |
| `app/src/test/kotlin/org/lsposed/lsprivilege/data/RootLoadPlanResolverTest.kt` | 测试候选匹配、fallback 和显式选择 | 锁定运行时 loader 策略 |
| `app/src/test/kotlin/org/lsposed/lsprivilege/data/KernelModuleLoaderCapabilityTest.kt` | 测试 help parser、失败和默认路径跳过 | 锁定显式模块 preflight |
| `app/src/test/kotlin/org/lsposed/lsprivilege/data/KernelModuleStagerTest.kt` | 测试 direct staging | 锁定应用侧文件契约 |
| `app/src/test/kotlin/org/lsposed/lsprivilege/data/KernelModuleIsolationTest.kt` | 测试编辑、导入、保存和导出隔离 | 证明 KO 不进入编辑结果 |
| `app/src/test/kotlin/org/lsposed/lsprivilege/shizuku/KernelModuleTransferTest.kt` | 测试 AIDL/PFD staging | 锁定 Shizuku 传输契约 |
| `docs/kernel_profiles/PROFILE_SCHEMA.md` | 记录内置模块字段 | 保持 schema 文档同步 |
| `docs/kernel_profiles/PROFILE_SCHEMA_ZH.md` | 记录内置模块字段 | 保持双语同步 |
| `docs/analysis/device-gates/PICO-ONECLICK-01.md` | 记录最终安装 APK 真机门禁 | 把发布声明绑定到设备证据 |

## 数据流与控制流差异

当前流程：

```text
installed manager directory
  -> libksud_module.so beside libksud.so
  -> root script
  -> ksud late-load --module
```

目标 direct 流程：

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

目标 Shizuku 流程：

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

不变量：

- profile 可以省略 `kernel_modules`，此时保持现有默认路径。
- 未支持的 loader ID 使 profile 无效。
- 每个 KernelSU 候选必须提供 `uapi`，且 `(loader, uapi)` 必须唯一。
  UAPI 缺失或不匹配都视为没有匹配候选。
- `apatch` 保持单候选，且不接受 `uapi`。
- 候选只能从 APK 内与自身 loader 相同的目录选择 asset。
- 匹配候选的模块未校验或缺失时不能运行。
- 没有匹配候选且 fallback 为 `false` 时禁止继续执行。
- 没有匹配候选且 fallback 为 `true` 时调用 loader 默认路径。
- 用户显式指定 Manager 时不回退到其他 Manager。
- 显式候选只有在其 loader 的 help 暴露 `--module` 且 probe 成功后才能继续。
- 没有候选并走 loader 默认路径时不要求 `--module` capability。
- direct 和 Shizuku 使用同一个 daemon、loader 和候选解析结果。
- 模块路径通过 CLI 参数传递，不通过新增环境变量传递。
- root 不读取应用私有 staging 路径。
- root-owned 临时模块是普通文件、权限为 `0600`，并在退出时清理。
- 一次运行最多加载一个 profile 候选模块。
- Zygote helper 路径与 W1/W2 route 机制保持不变。

## 兼容与回滚

现有 profile 未填写 `kernel_modules` 时继续走当前 Manager 默认路径。缺省 `fallback_to_loader_default = true`，因此 GKI 和未配置模块的 profile 保持现有行为。

模块字段只来自内置 profile。导入 profile、sparse override、高级编辑和普通导出都不能创建或覆盖它们。

回滚需要移除内置字段、KO asset、staging、CLI 参数、AIDL/PFD 参数、native transfer 和 root script 参数。PRIV1、Zygote、W1/W2 和现有 Manager 默认路径保持不变。

KernelSU PR #4054 合入后可以把配套 `ksud` 替换为上游 Manager 提供的 `late-load --module`，但该迁移不属于当前门禁。

## 验证矩阵

| 批次 | 命令或观察 | 预期 |
|---|---|---|
| Profile 解析 | `./gradlew :profile-core:test --tests '*ProfileResolverTest'` | 内置字段合法，imported/override 字段被拒绝 |
| 模块计划 | `./gradlew :app:testDebugUnitTest --tests '*KernelModulePlanTest'` | 候选、重复 loader、布尔缺省和非法字段符合预期 |
| 编辑隔离 | `./gradlew :app:testDebugUnitTest --tests '*KernelModuleIsolationTest'` | 编辑、保存、普通导出和用户 profile 导出不含模块字段 |
| Direct staging | `./gradlew :app:testDebugUnitTest --tests '*KernelModuleStagerTest'` | 大小、摘要、原子写入、缺失 asset 和清理通过 |
| Shizuku staging | `./gradlew :app:testDebugUnitTest --tests '*KernelModuleTransferTest'` | daemon、元数据、PFD 和 shell-owned 文件一致 |
| Manager 选择 | `./gradlew :app:testDebugUnitTest --tests '*ManagerScannerTest'` | 显式 Manager 不回退，自动模式保持稳定顺序 |
| Loader 能力 | `./gradlew :app:testDebugUnitTest --tests '*KernelModuleLoaderCapabilityTest'` | 显式模块要求 `--module`，默认路径跳过，probe 失败 fail closed |
| Manager 权限 | `make -C src native-host-tests` 与 PICO 冷启动门禁 | App 选择的 daemon 与脚本 daemon 相同，脚本不会发现其他 Manager |
| Native CLI | `make -C src native-host-tests` | `--kernel-module` 解析、fd 所有权和错误路径通过 |
| Native transfer | `make -C src native-host-tests` | root-owned 文件、复制、摘要、参数和清理通过 |
| Victim staging | W2 后的 uid=0 victim 执行 `mkstemp`、`write`、`fsync` | Seccomp 仍启用时文件创建和写入成功 |
| Native 构建 | `ANDROID_NDK_HOME=... make -C src lsprivilege zygote-exec` | 零告警构建成功 |
| Native lint | `make -C src lint-tidy` | 零 findings |
| 攻击形状 | `python3 tools/cmp_disasm.py <baseline> build/native/lsprivilege` | 仅允许的地址重定位 |
| APK 构建 | `./gradlew :app:assembleDebug` | 构建成功 |
| APK 内容 | 对打包 asset 执行 `unzip -l` 与 `sha256sum` | KO、notice、摘要和 profile 存在且身份正确 |
| Raw asset 契约 | `unzip -lv`、解包摘要和 `KernelModuleStagerTest` | KO 为 `Stored`，源文件与解包字节一致，流式读取执行声明大小上限 |
| 安装组合 | 在 PICO 安装配套 Manager、配套 daemon 和 LSPrivilege APK | 组合与门禁记录一致 |
| 配对构建 | 检查构建记录、KO 固定值和 Manager 证书 | 源码、UAPI、证书大小与摘要、headers、config 和工具链一致 |
| Manager 识别 | 只读查询 `GET_MANAGER_APPID`，并从 Manager 进程读取 `MANAGER` 标志 | 返回 package UID，且 Manager 身份标志已设置 |
| UAPI | 对比 `ksud --version` 与 `ksud debug info` | daemon UAPI 与 kernel UAPI 相同 |
| 冷机门禁 | 冷启动，打开 LSPrivilege，只点一次“执行” | W1/W2、Zygote、root-owned 模块、late-load 和 root 全部成功 |
| Direct/Shizuku 一致性 | 分别执行两条路径 | daemon、loader、候选、KO 摘要和结果一致 |
| 回退检查 | 使用没有候选的 GKI profile，fallback 为 `true` | 调用 loader 默认路径且不传模块参数 |
| 禁止回退 | 使用没有候选的 profile，fallback 为 `false` | 在 W1 前停止并报告没有匹配候选 |
| 候选损坏 | 使用错误大小或 SHA-256 | 攻击不启动，且不回退默认模块 |
| 显式 Manager 失败 | 指定缺少 daemon 或候选的 Manager | 不尝试其他 Manager |
| 传输失败 | 模拟 PFD、staging、复制或摘要失败 | 不执行 late-load，不留下临时文件 |
| 脚本长度 | 记录生成 root script 字节数 | 低于缓冲区上限并留有明确余量 |
| 稳定性 | 冷机门禁重复两次 | 无 panic、无意外重启，SELinux 恢复 Enforcing |

最终门禁必须确认 root-script 日志使用 root-owned 临时模块路径，Manager 同目录模块路径不存在，并记录 APK、KO、daemon、Manager 证书和工具链身份。门禁还必须确认 Manager appid 等于 package UID、Manager 进程获得 `MANAGER` 标志、kernel 与 daemon UAPI 相同。Manager 证书只作为构建与门禁证据，不作为 profile 或运行时校验项。

## 明确保留

- 保留 PR #1054 的通用 Zygote 交接。
- 保留 PICO profile 几何与 select-stack route。
- 保留 W1/W2、waiter 所有权、清理顺序与 route 生命周期。
- 保留非 PICO release 的 Manager 扫描和默认 KMI 路径。
- 保留 APatch 现有行为。
- 保留本仓库之外的 KernelSU 源码与 carrier APK。
- 保留 PRIV1 wire 和 native profile 结构。
- 把 support pack 与插件 SDK 工作保留到独立设计批次。

## 进度

- [x] 从同一源码基线重建配套 Manager、daemon 和 KO，并记录证书身份、UAPI、补丁和工具链。
- [x] 加入模块来源、许可证 notice 和摘要。
- [x] 完成 profile-core 结构校验和 imported/override 拒绝。
- [x] 完成 projection 字段剥离和 invalidPaths 数组保护。
- [x] 增加 BuiltinProfileCatalog 类型化模块计划、APK asset 校验和应用私有 staging。
- [x] 使用 `ACCESS_STREAMING` 打开 KO asset，`.ko` 不压缩打包，并校验 APK 解包字节。
- [x] 增加 native staged 文件消费；direct/Zygote 路径已通过 PICO 冷启动门禁。
- [x] 打通 direct 和 Shizuku 的共享解析结果。
- [x] 集中实现 loader ID，并通过 `RootLoadPlan` 统一解析 Manager、daemon、loader 和候选。
- [x] 在 W1 前验证显式 loader 暴露 `late-load --module`；默认 loader 路径不探测。
- [x] 让 Kotlin 已选择的 daemon 在 root script 中保持权威，只有没有选择结果时才允许 Manager 发现。
- [x] 打通 CLI、fd、root-owned 临时文件和 root script。
- [x] 运行 host、定向 Kotlin、构建、lint、APK 检查，并完成攻击函数反汇编人工等价核验。
- [x] 完成两次 PICO 冷机一键门禁及负向门禁。
- [x] 生成可安装 debug fork APK 与校验和。
- [x] 使用当前 APK 完成最终冷启动门禁。
- [x] 完成 CR R1-R7：direct/Shizuku 共用执行门闩、staging `0700`、
  POSIX shell quoting、Manager daemon 目录绑定、运行时候选 fail
  closed、root 临时模块兜底清理、摘要取首字段和覆盖重置入口。
- [x] 使用 CR 加固 APK
  `c5964380ece964b3404ee3d8907d1bd6c7de517ad688fac58b889133b6437031`
  完成冷启动门禁，并验证冷启动前的 root-owned 遗留模块被清理。
- [x] 使用干净的 `4d07d2fa` 构建完成 signed release 门禁，覆盖精确“执行”
  点击、推荐值写入 native profile、KO staging 与 late-load、遗留文件清理及
  非法 override 恢复。
- [x] 为 `apatch` 候选加入固件专用 KernelPatch `0.14.0` KO，并记录完整源码、构建输入、许可证和摘要。
- [x] 在 PICO 上验证 APatch 官方 Manager `11307`、自定义 KO 加载、AndroidPatch 安装和冷启动持久化。
- [x] 使用打包了两个 loader 候选和 KernelPatch asset 的最终 signed release APK 通过冷启动门禁。

B3b direct/Zygote 门禁使用 APK SHA-256
`5d3c20ab1651fcaa6bdc88d20bbcbcc842ef3f908d5582cb583b22f77d153802`，
冷启动 boot ID 为 `11096ce3-ef4b-403d-a653-7fb8268ecd2f`。root script
加载的是 W2 victim 创建的 `/data/local/tmp/.lsprivilege_module.*`，
`late-load exit=0`，最终 `kernelsu` 为 Live、`su` 可用且 SELinux 恢复
`Enforcing`。

I4 Shizuku 门禁使用 APK SHA-256
`6467e51865306125d57f97cae988176ec49a70de144ea23ec24a26a7c71d7017`，
两次冷启动 boot ID 分别为 `502bec03-60c9-44f4-b236-a481958d8514` 和
`c4663c2b-9497-414b-b327-3df16471154f`。App 通过 AIDL transaction 4
把 KO 作为 `ParcelFileDescriptor` 发给 UserService。UserService 创建
shell-owned `0600` staging 文件，native 以
`Seccomp=0 Seccomp_filters=0` 运行，W2 创建 root-owned 临时 KO，
`ksud late-load --module` 退出码为 0。最终 KernelSU 为 Live、`su` 可用、
SELinux 恢复 `Enforcing`，两级 staging 文件均已删除。

负向门禁保持 KO asset 为 422208 字节，在 PFD 边界声明为 422209 字节。
UserService 在 native 启动前以 `kernel module size mismatch` 失败。活动
runtime 目录保持为空，没有 root script 或 KSU 日志，KernelSU 仍为 Live，
boot ID 未变化。

I1 多 loader 门禁使用 APatch 第一、KernelSU 第二的验证 profile。在设备
只安装 KernelSU Manager 时，LSPrivilege 选择了 KernelSU daemon 和 asset，
并完成冷启动 root。APatch-only 负向 profile 在 native 启动前失败，没有
新增 KSU 日志。最终发布版冷启动 APK SHA-256 为
`1c054e7e79397031f9334a8c0231d3fe9a447c4bdfb3f6826c0f3ba8c8e57315`，
boot ID 为 `1905af99-a89b-4b71-99ce-6b46058dc897`。

I2 使用 clean upstream `ksud 3.3.1-68-g3435170b` 做负向门禁。该 daemon 的
help 不含 `--module`，App 在 native 和 W1 前以
`ksud does not support late-load --module` 停止；native 日志保持 0 字节，
KSU 日志计数仍为 38。恢复配套 `ksud 3.3.1-70-g24d0b541` 后，新的冷启动
记录能力验证成功并完成完整 root。正向 boot ID 为
`ef51ce41-85ae-43a4-a899-0f0bf4fc6796`，APK SHA-256 为
`09a015140eba01ad96b4f3c8a819cdb468775511b6768f1ec49103b97fb3996c`。

I3 冷启动门禁使用 APK SHA-256
`1b6b64d1d354354c2aae40684443f63ed50b759cfebde519268173c12b7ccd11`，
boot ID 为 `11a4d6c8-79fe-4d5f-a6d8-b65a2fc4658b`。App 选择了
`me.weishu.kernelsu` 的 `libksud.so`，root script 以
`manager source=selected` 记录了完全相同的绝对路径和 `mod=kernelsu`，
没有 `manager source=discovered`。W1/W2、Zygote handoff、root-owned KO
staging、`late-load --module`、uid 0 和 SELinux 恢复全部通过。

I5 门禁使用 APK SHA-256
`5d3bdc0a0311775af1258dbf75bfcf80f1057a83a3ab631457eaeb85d3464664`。
第一次冷启动复用了应用私有目录中的旧 staging 文件，因此不作为 I5 证据。
清空该缓存后，最终冷启动记录 `kernel module asset verified and staged`，
创建了 422208 字节、权限 `0600`、摘要正确的文件。最终 boot ID 为
`169e78c3-87f5-496d-bdbb-dec191892ea7`。W1/W2、Zygote handoff、
`late-load --module`、uid 0、SELinux 恢复和 pstore 为空检查全部通过。

2026-12-12 CR 加固门禁使用 APK SHA-256
`c5964380ece964b3404ee3d8907d1bd6c7de517ad688fac58b889133b6437031`，
冷启动 boot ID 为 `5d3093ea-4b6b-44f3-8073-44f2d135e5b5`。当前代码增加了
direct/Shizuku 共用执行门闩、`0700` staging 与过期临时文件清理、POSIX
shell quoting、Manager daemon 目录绑定、完整运行时候选校验、root 临时模块
清理、可移植摘要提取和覆盖重置入口。一次执行完成 W1/W2、Zygote handoff、
root-owned KO 加载和 SELinux 恢复；冷启动前创建的 root-owned 遗留模块被
删除，没有临时模块残留，boot ID 未变化。

2026-12-14 使用同一 APK 完成第二次冷启动，boot ID 为
`d5afc4f5-d269-4913-ad77-38ac6613b7eb`。W1/W2、Zygote handoff、root-owned
KO、`late-load --module`、uid 0、SELinux 恢复和 pstore 为空检查再次通过。
冷启动前的 `.lsprivilege_module.repeat-stale` 和本次临时 KO 均已清理。
第一次触发因旧 harness 的子串选择器误点“通过 Shizuku 执行”而被排除；
重新冷启动后使用精确 `^执行$` 节点完成验收。

此前 2026-12-14 的 release 验证发现 UI 显示推荐 Zygote 已启用，但推荐值
没有写入 native 文档；native 仍执行 W3，root shell 继承 seccomp 后被 `SIGSYS`
终止。同时还发现非法 builtin-only sparse override 会阻止进入编辑会话，原编辑
器内的重置按钮因此不可达。修复后 UI 与 native 共用同一套“显式值优先，否则
采用推荐值”的 toggle 解析，且 profile 无效时参数配置页直接显示“重置覆盖
设置”。

两笔修复提交为 `3da59d0c` 和 `4d07d2f`，并从干净的 `4d07d2fa` 构建了
`LSPrivilege-v1.2(627)-arm64-v8a-release.apk`，SHA-256 为
`c29bf76aefec1ef5a10a7e79add7e2b30a3cfc384380cc1a9e4949f0235b08a6`。
在冷启动 boot ID `e34c620c-f99f-4b20-ae00-be919d942dba` 上，W1 和 W2 均为
`clean=1/1`，W3 被跳过，Zygote helper 提交 `zygote child=12696 exec submitted`，
root script 记录 `Seccomp: 0`，`late-load --module` 退出码为 0，`su` 返回
uid 0，SELinux 恢复 `Enforcing`，pstore 为空。冷启动前的
`.lsprivilege_module.release627-stale` 占位文件和本次临时 KO 均已删除。
627 上的非法 override 负向门禁和 UI 恢复也通过；注入的测试偏好随后被删除，
重新冷启动后由 `PicoVerify` 确认 `受支持`、`配置已就绪` 和 `执行` 恢复。

本次测试的制品是从干净 `4d07d2fa` 构建的 versionCode 627 APK。用于归档本
门禁记录的 docs-only 提交不包含代码改动，也不会重新构建或替换该 APK。
