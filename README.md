# Carpet CsOH Addition

适用于 **Minecraft 1.20.1 ~ 26.3（Fabric + Carpet）** 的多版本独立服务端扩展模组：无需修改 Carpet 源码、无需客户端安装，提供**原生 `/player` 区间语法 (`..`)、批量假人控制、多向直线阵列**以及**趣味互动整活指令 `/playerfun`**。

---

## 支持的 Minecraft 版本（v1.2.0 全版本矩阵）

每个版本均通过官方 Modrinth Maven `fabric-carpet` 编译验证，可直接前往 [Releases](https://github.com/CsOH-Lawrence/carpet_CsOH_Addition/releases) 下载对应版本的 JAR：

| 构建目标 | 兼容游戏版本 | 所需 Java | 依赖 Fabric Carpet |
|---|---|---|---|
| `+mc1.20.1` | `1.20` – `1.20.1` | Java 17+ | `1.4.112` |
| `+mc1.20.4` | `1.20.3` – `1.20.4` | Java 17+ | `1.4.128` |
| `+mc1.21.1` | `1.21` – `1.21.1` | Java 21+ | `1.4.147` |
| `+mc1.21.4` | `1.21.4` | Java 21+ | `1.4.161` |
| `+mc1.21.8` | `1.21.7` – `1.21.8` | Java 21+ | `1.4.177` |
| `+mc1.21.11` | `1.21.11` | Java 21+ | `1.4.194` |
| `+mc26.1` | `26.1` – `26.1.2` | Java 25+ | `26.1` |
| `+mc26.2` | `26.2` | Java 25+ | `26.2` |
| `+mc26.3` | `26.3` | Java 25+ | `26.3` |

---

## 更新日志

### v1.2.0 — 全主流多版本支持
- **新增 9 个主流 Minecraft 版本构建矩阵**：覆盖 `1.20.1`、`1.20.4`、`1.21.1`、`1.21.4`、`1.21.8`、`1.21.11`、`26.1`、`26.2`、`26.3`。
- **移除本地硬编码 Carpet JAR 依赖**：全部直接从 Modrinth Maven (`maven.modrinth:carpet`) 拉取官方 `fabric-carpet`，开箱即可独立构建。
- **抽取轻量 `CsOHCompat` 适配层**：核心业务代码 100% 共享，仅隔离少量版本 API 差异（`GameProfile`/`NameAndId`、`kill`、`teleportTo`、26.3 新版 `isSwinging` 等）。
- **新增 GitHub Actions CI 矩阵工作流**：每次 Push / Tag 自动编译全部 9 个版本并上传至 Release。

### v1.1.0 — 核心功能升级
1. **原生 `/player` 区间语法真正可用（`..` 分隔符）**
   - 直接在原版 `/player` 指令里写 `/player sl1..10 spawn`、`/player bot01..10 kill`（支持前导零补齐，原版客户端免引号直通 Brigadier 校验，向下兼容 `~`）。
2. **`/playerbatch` 全面增强**
   - 新增 `all`、`prefix <前缀>`、`list [前缀]` 子命令、动作 Tab 自动补全、拦截危险的批量 `shadow`、离线服未开 `allowSpawningOfflinePlayers` 自动提示。
3. **`/playerline` 增强**
   - 方向新增 `up`、`down`、`forward`（沿执行者当前视线方向），并支持可选 `[gamemode]`。
4. **全新趣味整活指令 `/playerfun`**
   - `wave`（人浪）、`stare`（全员凝视）、`gather`（扇形集合）、`dance`（同步蹦迪 40~240 BPM）、`mirror`（影分身镜像）、`stop`（一键停止并重置）。
5. **可配置 Carpet 规则 & 权限加固**
   - `/carpet csohMaxBatchSize`（默认 `100`，`1~500` 可调，支持中英文翻译）；全部指令统一接入 `CommandHelper.canUseCommand(source, CarpetSettings.commandPlayer)`。

---

## 指令速查

### 1. 原生 `/player` 区间（最便捷）

```mcfunction
/player sl1..10 spawn
/player bot01..10 spawn at ~ ~ ~ facing 0 0
/player sl1..10 use continuous
/player sl1..10 stop
/player sl1..10 kill
```

### 2. 批量控制 `/playerbatch`

```mcfunction
/playerbatch sl 1 10 spawn              # 生成 sl1 .. sl10
/playerbatch sl 1 10 spawn at ~ ~ ~ facing 0 0
/playerbatch all kill                   # 一键移除全部在线假人
/playerbatch prefix farm use continuous # 控制所有 farm 开头的假人
/playerbatch list                       # 查看在线假人列表与坐标
```

### 3. 直线阵列 `/playerline`

```mcfunction
/playerline row 6 east 2                # 沿东向每 2 格生成 row1..row6
/playerline tower 5 up 2 creative       # 垂直向上生成 5 个创造假人
/playerline team 8 forward 1.5          # 沿当前朝向直线生成 8 个假人
```

方向支持：`north`、`south`、`east`、`west`、`up`、`down`、`forward`。

### 4. 趣味整活 `/playerfun`

```mcfunction
/playerfun wave all 3                   # 全体假人每 3 tick 依次起跳人浪
/playerfun stare all                    # 全体假人瞬间盯住你
/playerfun gather prefix team 4         # 把 team* 假人排成半圆集合在你面前
/playerfun dance all 128                # 128 BPM 同步蹦迪
/playerfun mirror prefix clone          # clone* 假人进入影分身镜像模式
/playerfun stop                         # 停止全部整活任务
```

---

## 规则与权限

- 默认启动时将 `commandPlayer` 设为 `0`（全员可用），若 `carpet.conf` 已配置则以 `carpet.conf` 为准。
- `/carpet csohMaxBatchSize <1~500>`：调整单次批量操作假人上限（默认 100）。
- 离线服务器召唤假人需先开启 `/carpet allowSpawningOfflinePlayers true`。

---

## 本地多版本构建

环境要求：JDK 25（通过 `--release` 自动为 1.20.x / 1.21.x / 26.x 输出对应字节码）。

```powershell
# 构建指定版本（可用：1.20.1 / 1.20.4 / 1.21.1 / 1.21.4 / 1.21.8 / 1.21.11 / 26.1 / 26.2 / 26.3）
.\gradlew.bat collectDist "-Ptarget=1.21.1"
```

所有构建产物自动归集到 `build/dist/carpet_CsOH_Addition-<版本号>+mc<游戏版本>.jar`。

## 许可证

MIT License
