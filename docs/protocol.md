# 璀璨宝熊 通信协议 v1 (`docs/protocol.md`)

- **传输层**：WebSocket (`/ws`)，UTF-8 JSON 文本帧，单帧上限 `64 KiB`（`65536` 字节）。
- **协议版本**：`protocolVersion = 1`，不兼容时服务端返回 `reject (code = UNSUPPORTED_PROTOCOL)`。
- **多态鉴别字段**：`type`。

## 客户端消息 (`ClientMessage`)

| `type` | 关键字段 | 说明 |
|---|---|---|
| `create_room` | `playerName` | 创建房间；手机直连仅允许 1 间，Ubuntu 服务端支持多房间 |
| `list_rooms` | — | 查询服务端当前房间列表 |
| `join` | `roomId`, `joinCode`, `playerName` | 凭房间号与加入码加入空位 |
| `rejoin` | `roomId`, `reconnectToken` | 断线后凭恢复令牌回到原座位 |
| `start_game` | `roomId` | 两人就绪后开始对局 |
| `action` | `roomId`, `matchId`, `actionId`, `expectedRevision`, `action` | 提交主动作或待处理动作；`actionId` 幂等去重，`expectedRevision` 乐观锁 |
| `rematch` | `roomId`, `matchId` | 终局后投票再来一局，双方同意后生成新 `matchId` |
| `leave` | `roomId` | 主动离开房间 |
| `ping` | `timestamp` | 心跳保活 |

## 服务端消息 (`ServerMessage`)

| `type` | 关键字段 | 说明 |
|---|---|---|
| `room_created` | `roomId`, `joinCode`, `seat`, `reconnectToken`, `seats` | 建房成功，返回独立恢复令牌 |
| `room_list` | `rooms` | 当前房间摘要列表 |
| `join_accepted` | `roomId`, `seat`, `reconnectToken`, `seats`, `canStart` | 加入或重连成功 |
| `lobby_updated` | `roomId`, `seats`, `canStart`, `rematchVotes` | 座位或投票状态变更 |
| `start_game` | `roomId`, `matchId`, `snapshot`, `seats` | 对局开始，下发该座位专属 `PlayerView` |
| `snapshot` | `roomId`, `snapshot`, `seats`, `rematchVotes` | 每次状态更新后向各座位下发各自裁剪后的 `PlayerView` |
| `reject` | `code`, `message`, `roomId`, `actionId` | 拒绝原因（如加入码错误、非本人回合、旧 revision） |
| `pong` | `timestamp` | 心跳响应 |
| `room_closed` | `roomId`, `reason` | 房主离开或断线超时（120秒）后通知关闭 |

## 隐私与状态隔离

- `PlayerView` **不包含**：牌堆顺序（仅含各等级剩余张数）、随机种子 `seed`、对手未购买的预留牌详情（仅含 `reservedCount`）以及对手的 `reconnectToken`。
