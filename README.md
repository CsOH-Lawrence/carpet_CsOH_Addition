# Carpet CsOH Addition

适用于 Fabric **Minecraft 26.1** + **Carpet** 的独立服务端扩展模组：无需修改 Carpet 源码、无需客户端安装，提供**原生 `/player` 区间语法、批量假人控制、多向直线阵列**以及**趣味互动整活指令**。

---

## v1.1.0 更新内容

### 新增功能
1. **原生 `/player` 区间语法真正可用（`..` 分隔符）**
   - 直接在原版 `/player` 指令里写 `/player sl1..10 spawn`、`/player sl1..10 use continuous`、`/player sl1..10 kill`！
   - 因为 `.` 属于 Brigadier `word()` 合法字符集（`0-9A-Za-z_-.+`），**原版客户端无需装任何 Mod 即可解析**，彻底解决之前 `~` 无法通过解析的问题。
   - 支持**前导零补齐**：`/player bot01..10 spawn` 会生成 `bot01` .. `bot10`，Tab 列表按顺序完美对齐。
2. **`/playerbatch` 全面增强**
   - 新增 `/playerbatch all <动作...>`：一键控制当前所有在线假人（如 `/playerbatch all kill` 一键清场）。
   - 新增 `/playerbatch prefix <前缀> <动作...>`：按前缀控制在线假人，无需记忆召唤编号。
   - 新增 `/playerbatch list [前缀]`：查看在线假人数量、所在维度与坐标。
   - 为 `<动作>` 补齐 Tab 自动补全，拦截危险的批量 `shadow`，离线服未开 `allowSpawningOfflinePlayers` 时给出提示。
3. **`/playerline` 增强**
   - 方向新增 `up`、`down`、`forward`（沿执行者当前视线方向），并支持可选 `[gamemode]`。
4. **全新趣味整活指令 `/playerfun`**
   - `/playerfun wave <all|prefix <前缀>> [间隔tick]`：**人浪（Mexican Wave）**，假人按顺序间隔依次起跳挥手。
   - `/playerfun stare <all|prefix <前缀>>`：**全员凝视**，所有目标假人齐刷刷转头盯住你的眼睛。
   - `/playerfun gather <all|prefix <前缀>> [半径]`：**扇形集合**，把目标假人整齐传送到你面前半圆队列并面向你。
   - `/playerfun dance <all|prefix <前缀>> [BPM]`：**同步蹦迪**，按节拍（40~240 BPM，默认 120）同步下蹲、起跳、挥手摇头。
   - `/playerfun mirror <all|prefix <前缀>>`：**影分身镜像**，目标假人实时同步你的视角朝向、潜行、疾跑与挥手。
   - `/playerfun stop [all|prefix <前缀>]`：立刻停止整活任务并重置动作包。
5. **可配置 Carpet 规则**
   - 新增 `/carpet csohMaxBatchSize`（默认 `100`，支持 `1~500`，附带中英文描述）。

### Bug 修复与安全加固
- 所有命令统一接入 `CommandHelper.canUseCommand(source, CarpetSettings.commandPlayer)`，不再绕过服务器的 `commandPlayer` 权限设置。
- 修复 `/playerline` 前缀超 16 字符时静默失败的问题。
- 假人被移除、领队玩家下线或关服时自动清理对应整活任务，避免内存残留。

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

## 本地构建

环境要求：JDK 25 + 旁路放置已编译的 Carpet 26.1 JAR（见 `build.gradle`）。

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-25.0.4'
.\gradlew.bat build
```

编译产物：`build/libs/carpet_CsOH_Addition-<版本号>.jar`。

## 许可证

MIT License
