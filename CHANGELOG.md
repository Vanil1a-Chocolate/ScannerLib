# Changelog

本项目从 1.1.0 开始对外发布。格式参考 Keep a Changelog，版本号遵循 SemVer。

## [1.1.0] - 2026-12-01

首个公开版本。

### 新增

- `@ScanAnnotations` 新增可选的 `include` / `exclude` 类名前缀过滤。
- 新增 `ScanFilter`、`ScanRequest`、`ScanRequests`。
- 新增 `io.scannerlib.spi` 包，区分模组作者 API 与加载器实现者 SPI。
- 新增 `ScanFilterTest`、`ScanRequestsTest`、`ScanEngineTest`、`ModRootResolverTest`。
- 新增 `verifyJar` 任务，检查 loader jar 是否包含完整 API/SPI/引擎类。
- 新增可复现归档、jar manifest 元数据、`META-INF/LICENSE`。
- 新增中英双语 README、架构文档和发布文档。
- 新增项目图标与可复现生成脚本（`assets/icon/`）。
- 新增中英文游戏内描述（NeoForge 模组列表 / Fabric Mod Menu）。
- 新增 GitHub Actions build / release workflow。

### 变更

- `scannerlib-neoforge` / `scannerlib-fabric` 不再直接编译 `api` 源码，改为嵌入 `scannerlib-api` 的构建产物。
- Fabric 的 mod root 解析拆分为 `ModRootResolver`，便于单测。
- NeoForge 入口只安装后端，索引与 Fabric 一样改为懒加载。
- NeoForge 依赖范围放宽到 `[21.1.0,)`。
- Fabric Loader 最低版本设为 `0.15.11`，并在 0.15.11 / 0.16.14 上验证。
- 版本号统一由根 `gradle.properties` 的 `mod_version` 管理。
- 统一作者信息为 `香子兰 (Vanilla)` / `Vanil1a-Chocolate`，并设置 GitHub 仓库地址。
- Gradle wrapper 改为官方分发地址并加入 SHA-256 校验。

### 说明

- 1.1.0 是首个公开版本，1.0.0 未公开发布。
- `ScannerBackend.find` 接收 `Collection<ScanRequest>`；SPI 在 minor 版本中仍可能演进。
- `scannerlib-api` 只用于编译，不要放进 `mods/`；运行时 API 类已包含在 loader jar 中。
