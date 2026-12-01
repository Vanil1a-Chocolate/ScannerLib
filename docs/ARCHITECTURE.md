# ScannerLib 架构

## 目标

ScannerLib 是一个**只做注解发现**的底层库：

- 扫描所有已加载模组中的指定注解。
- 提供与加载器无关的只读索引。
- 不注册物品/方块，不生成资源，不依赖 Minecraft 类。

## 模块与依赖方向

```text
api  ──────────────►  neoforge  ──►  NeoForge
 │                      │
 └────────────────────►  fabric    ──►  Fabric Loader + ASM（由 Loader 提供）
```

- `api` 只依赖 JDK。
- `neoforge` 依赖 `api` + NeoForge。
- `fabric` 依赖 `api` + Fabric Loader + ASM。
- 两个 loader jar 都嵌入 `api` 的构建产物，因此发布时只需安装对应 loader jar。
- `test-neoforge` / `test-fabric` 只用于集成验证，不参与发布。

## 包边界

| 包 | 职责 | 稳定性 |
| --- | --- | --- |
| `io.scannerlib.api` | 模组作者使用的注解、索引、结果和过滤器 | major 内源码兼容 |
| `io.scannerlib.spi` | `ScannerBackend`、`ScanRequest`、`ScannerPlatform`、`ScanRequests` | minor 可能演进 |
| `io.scannerlib.internal` | `ScanEngine` 等实现细节 | 无保证 |

不要把 `internal` 类型暴露给模组作者；新增公共能力优先放在 `api`。

## 扫描流程

1. 加载器入口安装 `ScannerBackend`。
   - NeoForge：`@Mod` 构造函数。
   - Fabric：`preLaunch` entrypoint。
2. 第一次调用 `AnnotationScan.index()`：
   1. `ScanEngine` 向 backend 请求 `@ScanAnnotations` 声明。
   2. 解析声明中的 `value`、`include`、`exclude`。
   3. 按注解类型合并过滤条件。
   4. 向 backend 请求匹配的使用点。
   5. 做最终过滤、排序，构建不可变索引。
   6. 缓存索引并记录日志。
3. 后续查询直接读缓存。

## 后端职责

### NeoForge

- 遍历 `ModList`。
- 读取 `ModFileScanData` 中的注解。
- 把 ASM `Type`、数组、枚举等归一化为普通 Java 值。
- 按请求过滤。

### Fabric

- 遍历 `FabricLoader.getAllMods()`。
- 用 `ModRootResolver` 解析 mod 根：
  - 生产环境：jar 或目录。
  - Loom 开发环境：`build/resources/main` + `build/classes/java|kotlin/main`。
- 用 ASM 解析 TYPE / FIELD / METHOD / CONSTRUCTOR 注解。
- 先扫描声明，再扫描使用点。
- 单个 root 扫描失败时记录 warning 并继续，避免一个坏 jar 阻止启动。

## 线程安全

- `AnnotationScan.index()` 使用双重检查锁；索引构建完成后不可变。
- `AnnotationHit` 是 record，`rawValues` 做不可变复制。
- `ScannerPlatform` 只允许安装同一类型的后端；正常加载器环境只有一个后端。
- `whenReady` 的回调在索引构建完成后执行；回调异常会被记录，不影响其他回调。

## 扩展点

- 新加载器：实现 `ScannerBackend`，在入口调用 `ScannerPlatform.install(...)`。
- 新过滤语义：优先改 `ScanFilter` / `ScanRequests`，并补单元测试。
- 新注解目标：扩展 backend 的解析逻辑，保持 `AnnotationHit` 的归一化格式不变。

## 测试策略

- `api`：纯 Java 单测，覆盖过滤器边界、请求合并、索引构建。
- `fabric`：ASM 扫描器单测 + dev root 推导单测。
- `test-neoforge`：NeoForge `runServer` 集成验证。
- `test-fabric`：独立 Loom 工程，覆盖 0.15.11 与 0.16.14。
- `verifyJar`：检查 loader jar 的嵌入内容和禁止项。

## 非目标

- 编译期代码生成。
- 注册表语义、资源生成、datagen。
- 自动索引所有注解（必须显式声明）。
- 多 Minecraft 版本的单 jar 兼容。
