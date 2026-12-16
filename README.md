# MoBoxGame-Proxy

MoBoxGame-Proxy 是 MoBoxGame 网络的 BungeeCord 路由插件，负责登录服、大厅服、游戏房间和常驻生存大服的分配、状态探测、队列、预约、传送、失败回退及短周期断线重连。

插件支持 `LOGIN`、`LOBBY`、`GAME`、`SURVIVAL` 四类服务器组；游戏房间按 MOTD 状态和容量选择，玩家断线后可在有效期内回到原比赛；常驻生存大服使用普通 ping 与容量校验直接连接。所有服务器地址、端口、组名、提示文本和超时值均通过配置文件维护，不使用 Redis。

## 安装/部署

1. 在 BungeeCord 代理的 `plugins/` 目录中同时安装：
   - `MoBoxGame-Lib-Bungee-*.jar`
   - `MoBoxGame-Proxy-*.jar`
2. 启动一次代理，首次启动会生成默认配置文件。
3. 编辑 `plugins/MoBoxGame-Proxy/servers.yml`，填写登录服、大厅服、游戏服和生存大服名称、地址、端口及所属组。
4. 编辑 `plugins/MoBoxGame-Proxy/groups.yml`，确认 `LOGIN`、`LOBBY`、`GAME`、`SURVIVAL` 组类型、`game-id` 和组级策略。
5. 编辑 `plugins/MoBoxGame-Proxy/config.yml`，根据部署情况设置认证、探测、队列、预约、重连和 MySQL。
6. 重启 BungeeCord，或执行 `/moboxproxy reload` 重载安全配置。
7. 如启用 MySQL，请先准备数据库账号并允许插件自动创建所需短表。

注意：

- 登录状态限制依赖 MoBoxGame-Auth。未部署 Auth 时，可将 `auth.require-authentication` 临时设为 `false` 进行路由联调。
- 登录服/大厅服可选发布 MoBoxGame-Lib MOTD 机器行；游戏房需要机器行并报告当前 `matchId`；`SURVIVAL` 只使用普通服务器 ping，不要求机器行。
- 同一个代理只应安装一份共享 `MoBoxGame-Lib-Bungee`，不要重复放置多个 Lib JAR。

## 配置文件

配置文件位于 `plugins/MoBoxGame-Proxy/`：

| 文件 | 用途 |
|---|---|
| `config.yml` | 探测、路由、认证、队列、预约、重连、MySQL、维护模式及权限节点 |
| `servers.yml` | 服务器名称、显示名称、地址、端口、所属组（含 `survival` 组示例）和启用状态 |
| `groups.yml` | 服务器组类型（含 `SURVIVAL`）、游戏 ID、队列开关、VIP 独立队列开关和满房权限 |
| `messages.yml` | 玩家提示、命令提示、重连提示和日志文本 |

常用配置说明：

- `routing.login-group`：玩家首次进入代理使用的登录服组。
- `routing.lobby-group`：登录成功、返回大厅及游戏结束后使用的大厅服组。
- `probe.interval-millis` / `probe.timeout-millis`：MOTD 探测周期与单次超时。
- `probe.failure-threshold`：连续失败多少次后标记服务器不可用。
- `routing.fallback-delay-millis`：服务器断开后执行回退检查的延迟。
- `routing.fallback-cooldown-millis`：同一玩家连续回退的防抖时间窗口。
- `routing.fallback-max-attempts`：单个防抖窗口内最多尝试的服务器数量。
- `queue.interval-millis`：队列调度周期；每轮每个游戏最多成功投放一名候选。
- `permissions.vip-queue`：VIP 独立队列权限节点，默认 `moboxgame.proxy.queue.vip`。
- `reservation.timeout-millis`：房间预约有效期。
- `reconnect.ttl-millis`：断线重连会话有效期。
- `reconnect.allowed-states`：允许重连的比赛状态，默认 `WAITING`、`COUNTDOWN`、`RUNNING`。
- `maintenance.enabled`：启动时是否进入全局维护模式。
- `mysql.enabled`：是否启用 MySQL 短预约和重连会话持久化。

修改服务器列表、服务器组或 MySQL 连接配置后需要重启代理；普通消息和安全超时可通过 `/moboxproxy reload` 重载。

## 命令表

### `/moboxproxy`

别名：`/mbp`、`/mbproxy`

| 命令 | 说明 | 权限 |
|---|---|---|
| `/moboxproxy help` | 查看可用命令 | 无 |
| `/moboxproxy status` | 查看代理状态、在线人数、服务器数和预约数 | `moboxgame.proxy.admin` |
| `/moboxproxy groups` | 查看服务器组、类型（含 `SURVIVAL`）和健康服务器数量 | `moboxgame.proxy.admin` |
| `/moboxproxy rooms [游戏]` | 查看全部 GAME 房间或指定游戏房间状态 | `moboxgame.proxy.admin` |
| `/moboxproxy queue [游戏]` | 查看全部 GAME 队列、指定游戏队列或个人队列状态 | `moboxgame.proxy.use` |
| `/moboxproxy join <游戏>` | 进入指定游戏；无可用房间时进入队列 | `moboxgame.proxy.use` |
| `/moboxproxy leave` | 离开当前游戏队列 | `moboxgame.proxy.use` |
| `/moboxproxy lobby` | 返回大厅，并禁止当前游戏误重连 | `moboxgame.proxy.use` |
| `/moboxproxy send <玩家> <服务器>` | 将在线玩家发送到指定纳管服务器 | `moboxgame.proxy.admin` |
| `/moboxproxy maintenance on` | 开启全局维护模式 | `moboxgame.proxy.admin` |
| `/moboxproxy maintenance off` | 关闭全局维护模式 | `moboxgame.proxy.admin` |
| `/moboxproxy maintenance status` | 查看维护模式状态 | `moboxgame.proxy.admin` |
| `/moboxproxy server <服务器> auto` | 恢复服务器自动探测状态 | `moboxgame.proxy.admin` |
| `/moboxproxy server <服务器> online` | 手动标记服务器在线 | `moboxgame.proxy.admin` |
| `/moboxproxy server <服务器> offline` | 手动标记服务器离线 | `moboxgame.proxy.admin` |
| `/moboxproxy server <服务器> drain` | 排空服务器，不再接受新玩家 | `moboxgame.proxy.admin` |
| `/moboxproxy room <服务器> close` | 关闭房间新玩家进入 | `moboxgame.proxy.admin` |
| `/moboxproxy room <服务器> open` | 重新开放房间 | `moboxgame.proxy.admin` |
| `/moboxproxy reload` | 重载安全配置和消息 | `moboxgame.proxy.admin` |

### `/queue`

| 命令 | 说明 | 权限 |
|---|---|---|
| `/queue` | 查看个人排队状态 | `moboxgame.proxy.use` |
| `/queue status` | 查看个人排队状态 | `moboxgame.proxy.use` |
| `/queue join <游戏>` | 加入指定游戏队列 | `moboxgame.proxy.use` |
| `/queue leave` | 离开当前游戏队列 | `moboxgame.proxy.use` |

### `/lobby` 与 `/hub`

| 命令 | 说明 | 权限 |
|---|---|---|
| `/lobby` | 返回大厅；在游戏服执行时先通知游戏服主动离开 | `moboxgame.proxy.use` |
| `/hub` | `/lobby` 的别名 | `moboxgame.proxy.use` |

## 权限表

| 权限节点 | 默认 | 说明 |
|---|---|---|
| `moboxgame.proxy.admin` | OP | 使用 `/moboxproxy` 管理子命令、维护模式、服务器状态、房间开关和重载 |
| `moboxgame.proxy.use` | 所有玩家 | 使用玩家路由、队列和返回大厅命令 |
| `moboxgame.proxy.queue.vip` | 未授予（建议由 SVIP+ 组持有） | 启用 VIP 独立队列；仍需游戏组开启 `vip-priority` |
| `moboxgame.vip.priority` | 未授予（仅兼容旧授权） | 旧节点兼容回退；新授权不再继续授予该节点 |
| `moboxgame.vip.joinfull` | 未授予 | 满房时允许尝试加入；最终容量由后端服务器确认 |

权限节点可以在 `config.yml` 和 `groups.yml` 中调整。权限由 LuckPerms 等 BungeeCord 权限插件提供。

## 负载均衡、排队与重连

### 负载均衡

- `LOGIN` 和 `LOBBY` 服务器按健康状态、利用率和探测延迟综合选择。
- `GAME` 房间必须处于可加入状态，并且在线人数与预约人数未超过最大人数。
- 连续探测失败达到阈值后，服务器会被标记为不可用。
- 管理员可通过 `server` 和 `room` 子命令临时覆盖自动状态。
- 当前服务器不可用时，代理会尝试切换到同类服务器；没有可用服务器时会提示玩家。

`LOGIN` 和 `LOBBY` 优先在本组内选择健康节点，只有本组全部不可用时才进入 `fallback-group`：

```yaml
groups:
  login:
    type: 'LOGIN'
    fallback-group: 'lobby'
  lobby:
    type: 'LOBBY'
    fallback-group: 'login'
```

- 未认证玩家不会从登录服组进入大厅服组，避免绕过 Auth 限制。
- 大厅组有健康节点时不会切换到登录服；大厅组全部不可用时才按 `fallback-group` 回退。
- 回退链带循环检测，不会在 `login` 与 `lobby` 之间无限切换。
- `DRAIN`、`OFFLINE` 节点不会参与组内选择或后续回退。
- 同一玩家短时间内连续回退次数受配置限制；无可用目标时会保留安全状态并明确提示。

### 排队

- 执行 `/moboxproxy join <游戏>` 或 `/queue join <游戏>` 后，代理优先寻找可用房间。
- 没有可用房间或房间满员时，玩家进入该游戏队列。
- 每个游戏分别维护 VIP 与普通两个 FIFO 队列。拥有 `moboxgame.proxy.queue.vip` 且游戏组开启 `vip-priority` 的玩家进入 VIP 队列，其他玩家进入普通队列；旧节点 `moboxgame.vip.priority` 仅作兼容回退。
- 两侧队列都有人时按 `VIP → 普通 → VIP → 普通` 严格 1:1 交替投放；只有一侧有人时连续放行该侧，不会让任意一侧永久抢占或饥饿。
- 队列位置按当前公平投放顺序计算；`/queue status` 与 Lobby 队列提示继续使用同一整数位置，并显示 VIP/普通类别。
- 持有 `moboxgame.vip.joinfull` 的玩家可以尝试满房进入，但后端仍会做最终校验。
- 队列由代理周期调度；成功预约后立即尝试传送。离线、未认证、已进游戏、失去权限或连接失败的候选会被清理或跳过，不破坏 1:1 轮转。
- 通过 Lobby 菜单离开队列时，提示由 Lobby 显示，Proxy 只同步移除队列。
- 玩家掉线、主动离开或代理重启会清理对应队列状态。

### 常驻生存大服（SURVIVAL）

- 在 `servers.yml` 中将生存节点（模板示例为 `survival-01`，端口 `25801`）的 `group` 指向 `survival`。
- 在 `groups.yml` 中配置 `survival` 组：`type: 'SURVIVAL'`、`fallback-group: 'lobby'`、`queue-enabled: false`、`vip-priority: false`，不需要 `game-id`。
- 已认证玩家从 Lobby 通过 BungeeCord `Connect` 直接连接目标 SURVIVAL 服务器；代理校验服务器健康状态和在线/最大人数容量后放行。
- 目标服务器离线、排空或满员时，代理会发送友好提示并取消本次切换，玩家留在当前 Lobby，不会被直接断线。
- 未认证玩家仍由原登录链路拦截；SURVIVAL 不创建房间预约、不进入游戏队列、不生成 `matchId`，也不发送游戏房间的 `PLAYER_CONNECT` / `PLAYER_LEAVE_GAME` 消息。
- SURVIVAL 健康探测只使用普通服务器 ping 的在线/容量，不要求 MOTD 机器行。
- 生存服异常断线或被踢出时只回退到 `lobby` 组，不回到登录服；Lobby/Auth 初始化和回退不会误选 SURVIVAL。
- `/moboxproxy groups` 会显示 SURVIVAL 组；`/moboxproxy rooms` 和 `/moboxproxy queue` 仍只处理 GAME。

### 断线重连

- 玩家在游戏服异常断线时，代理记录原服务器、游戏、`matchId` 和断线时间。
- 玩家重新登录并通过 Auth 后，代理读取原游戏服最新 MOTD。
- 只有服务器仍在线、比赛状态为允许状态，并且 MOTD 中的 `matchId` 与原会话完全一致时才会恢复原游戏。
- 过期、比赛变化、服务器离线或状态不允许时，会清理会话并进入大厅。
- 在游戏服执行 `/lobby` 或 `/hub` 视为主动离开，代理会通知游戏服禁止建立重连会话。
- 正常游戏结束、主动返回大厅、被代理踢出或切换服务器不会触发误重连。

## 兼容性

- 适用于兼容 BungeeCord 插件接口的代理服务端。
- 兼容 Java 8 及以上运行环境；较新的 BungeeCord 版本按自身要求使用 JDK 17 或更高版本。
- 登录服、大厅服、游戏服和生存大服可使用不同 Minecraft 版本，客户端协议兼容由 ViaVersion / ViaBackwards 负责。
- 登录服、大厅服可使用 MoBoxGame-Lib 标准 MOTD 状态，游戏房需要提供可选的 `matchId`；SURVIVAL 仅依赖普通服务器 ping 容量信息。
- 登录状态与权限由 MoBoxGame-Auth 和 LuckPerms 协同维护。
- MySQL 可选；关闭时预约和重连会话仅保存在内存中。
- 不使用 Redis。

## 常见问题

**玩家一直停在登录服**

确认 MoBoxGame-Auth 已安装并发送认证成功消息；检查 `auth.require-authentication`、`auth.trusted-servers` 和 `auth.trusted-proxy-ids`。

**大厅或登录服无法分配**

检查 `servers.yml` 中的地址、端口和组名，确认对应服务器正在监听且 MOTD 探测成功。

**生存大服无法进入**

确认 `groups.yml` 中对应组使用 `type: 'SURVIVAL'`，`servers.yml` 中目标生存服务器已启用且普通 ping 成功，当前在线人数小于最大人数，并确认玩家已完成认证。满员或离线时玩家会留在当前 Lobby。

**游戏房一直不可加入**

确认游戏房 MOTD 状态为 `IDLE`、`WAITING` 或 `COUNTDOWN`，游戏 ID 与 `groups.yml` 一致，且在线人数加预约人数未超过最大人数。

**玩家没有进入 VIP 队列**

确认游戏组开启 `vip-priority`，并确认玩家拥有 `moboxgame.proxy.queue.vip`（旧 `moboxgame.vip.priority` 仅作兼容回退）。新授权请只授予新节点，并优先配置给 SVIP+ 组。

**玩家断线后没有回到原游戏**

检查重连会话是否过期、原服务器是否在线、比赛状态是否允许，以及 MOTD `matchId` 是否仍与断线时完全一致。

**主动返回大厅后仍尝试重连**

确认 `/lobby`、`/hub` 和游戏结束流程都通过代理返回大厅，并检查游戏服是否正确处理主动离开通知。

**玩家不能直接跳转某台服务器**

代理默认阻止直接前往未纳管服务器和直接进入游戏房；已认证玩家从 Lobby 直连健康且有容量的 SURVIVAL 服务器会正常放行。游戏房请通过大厅菜单、`/moboxproxy join` 或管理员 `send` 命令路由。

**修改配置后部分内容没有生效**

服务器列表、服务器组、MySQL 和重连表名变化需要重启代理；消息和多数安全超时可以使用 `/moboxproxy reload`。

**启动出现 Lib 类冲突**

确保代理 `plugins/` 中只保留一份共享 `MoBoxGame-Lib-Bungee`，不要同时安装重复的 Lib 包。
