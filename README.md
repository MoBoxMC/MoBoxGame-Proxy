# MoBoxGame-Proxy

MoBoxGame BungeeCord 路由、MOTD 探测、排队、预约与回退插件。

## 功能

- `LOGIN` / `LOBBY` / `GAME` 服务器组配置与负载均衡。
- 异步 ping 与 Lib MOTD 机器行解析。
- VIP 优先队列、内存预约和可选 MySQL 短预约兜底。
- 游戏断线重连会话、MOTD `matchId` 校验和主动离开协议。
- 登录服、大厅服、游戏房传送及失败回退。
- 全局维护、服务器手动状态、房间关闭和管理命令。
- 不使用 Redis。

## 构建

```powershell
.\build.ps1
```

构建使用共享工作区 Maven 仓库 `..\.m2repo`，输出：

```text
target/MoBoxGame-Proxy-0.1.0-SNAPSHOT.jar
```

## 文档

- 总体规划：`../Plan/总体开发规划.md`
- 本插件开发文档：`../Plan/MoBoxGame-Proxy-开发文档.md`
- Maven 依赖：`MoBoxGame-Lib-Bungee` 0.1.0-SNAPSHOT（provided）
- 运行依赖：共享插件 `MoBoxGame-Lib`（与 Proxy 一起放在代理 `plugins/`）

Proxy JAR 不包含 `org/moboxmc/MoBoxGame/Lib/**`，启动时通过 `BungeeLibProvider` 获取共享 `LibApi`。

## 开发约定

- 代码风格保持 Java 8，classfile 目标 52。
- BungeeCord API 锁定 `1.16-R0.4`。
- 配置与玩家消息使用中文注释。
- 所有服务器地址、端口、组名、消息和超时值均从配置读取。

## GitHub Actions 自动构建

- push / pull request：自动执行 Maven 构建和测试。
- 推送 `v*` 标签：自动构建并创建 GitHub Release，附加 JAR 和 SHA256SUMS.txt。

