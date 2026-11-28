# 聚合支付 + 自动对账平台

一个面向中小 SaaS 的支付中台演示项目：**不只把钱收进来，还能保证账对得上。**

覆盖支付系统最核心的几件事：状态机、幂等、回调验签与防重放、复式记账、本地消息表、超时补偿、每日对账、差错处理。

## 技术栈

- Spring Boot 3.3.5 / Java 17
- MySQL 8.0 + MyBatis-Plus 3.5.7
- Redis 6.x（防重放 nonce、分布式锁）
- RabbitMQ 3.x（支付成功异步通知）
- 前端：单文件 Vue 3 + CDN（无需构建，随 Spring Boot 静态资源发布）

## 架构

```
                    ┌──────────────────────────────┐
  商户/业务方 ──────▶│  PayOrderController          │
                    │  创建支付单 / 发起支付 / 查询  │
                    └───────────┬──────────────────┘
                                │
                    ┌───────────▼──────────────────┐
                    │  PayOrderServiceImpl         │
                    │  状态机 + 条件更新（CAS）      │
                    └───────┬──────────────┬───────┘
                            │              │
              ┌─────────────▼───┐    ┌─────▼──────────────┐
              │ PayChannelClient│    │ PaySuccessHandler  │
              │  （适配器接口）  │    │ 统一成功入口        │
              └─────┬───────────┘    └─────┬──────────────┘
                    │                      │ 同一事务
        ┌───────────▼──────────┐   ┌───────▼─────────────────────────┐
        │ MockChannelClient    │   │ ① 更新支付单状态                │
        │ 模拟渠道（落库）      │   │ ② 复式记账（借/贷两条分录）      │
        └───────────┬──────────┘   │ ③ 写入本地消息表（待投递）       │
                    │              └───────┬─────────────────────────┘
                    │ 异步回调             │ 定时投递
        ┌───────────▼──────────┐   ┌───────▼──────────┐
        │ PayNotifyController  │   │ RabbitMQ         │
        │ 验签/防重放/幂等      │   │ pay.exchange     │
        └──────────────────────┘   └───────┬──────────┘
                                           │
                              ┌────────────▼─────────────┐
                              │ BizNotifyListener        │
                              │ Redis 幂等去重            │
                              └──────────────────────────┘

  定时任务：
  ├─ CompensateTask   扫描超时 PAYING 单 → 主动查单 → 修正状态
  ├─ MessageTask      扫描待发送消息 → 投递 → 指数退避重试
  └─ ReconTask        每日对账 → 生成批次与差错明细
```

## 核心能力

| 模块 | 说明 |
|---|---|
| 支付单状态机 | `INIT → PAYING → SUCCESS/FAILED/CLOSED`，非法迁移直接拒绝，终态不可变 |
| 创建幂等 | 业务单号 + 应用 ID 唯一索引，重复创建返回同一笔支付单 |
| 模拟支付渠道 | 可模拟正常支付、重复回调、金额篡改、回调丢失四种场景 |
| 回调安全 | HMAC-SHA256 验签 + 时间戳窗口 + Redis nonce 防重放 + 回调流水唯一索引 |
| 超时补偿 | 定时扫描滞留 PAYING 单，主动调渠道查单，回调丢了也能自愈 |
| 复式记账 | 每笔支付生成借贷两条分录，校验借贷平衡，余额原子更新 |
| 本地消息表 | 状态变更、记账、消息落库同一事务，定时投递 + 指数退避重试 |
| 每日对账 | 本地流水 vs 渠道账单逐笔比对，产出批次汇总与差错明细 |
| 差错处理 | 补单 / 挂账 / 忽略，处理留痕，重跑对账不丢失处理记录 |
| 分布式锁 | Redis `SET NX EX` + token 校验释放，避免多实例重复执行定时任务 |
| 管理后台 | 支付单、对账批次、差异明细、本地消息可视化 |

## 快速开始

### 环境

- JDK 17
- MySQL 8.0
- Redis 6.x
- RabbitMQ 3.x

### 1. 建库

```sql
CREATE DATABASE pay_recon DEFAULT CHARACTER SET utf8mb4;
```

表结构由 `src/main/resources/schema.sql` 在启动时自动创建（`IF NOT EXISTS`，可重复执行）。

### 2. 配置

复制 `src/main/resources/application-local.yml` 并按本机环境修改：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/pay_recon?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
    username: root
    password: "your-password"
  data:
    redis:
      host: localhost
      port: 6379
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
```

> `application-local.yml` 已在 `.gitignore` 中排除，不会被提交。

### 3. 启动

```bash
mvn spring-boot:run
```

访问管理后台：<http://localhost:8083/>

## 接口清单

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/pay/orders` | 创建支付单（幂等） |
| POST | `/api/pay/orders/{payNo}/pay` | 发起支付（调用渠道下单） |
| POST | `/api/pay/orders/{payNo}/close` | 关闭支付单（状态机校验） |
| GET | `/api/pay/orders/{payNo}` | 查询支付单 |
| GET | `/api/pay/orders` | 最近 50 笔支付单 |
| POST | `/api/pay/notify` | 渠道异步回调（验签 + 防重放 + 幂等） |
| POST | `/mock-channel/trades/{tradeNo}/pay` | 模拟渠道支付，`simulate=NORMAL/DUP/AMOUNT_TAMPER/LOST` |
| GET | `/api/ledger/flows?bizNo=` | 查询某笔业务的记账分录 |
| GET | `/api/ledger/accounts` | 账户余额 |
| GET | `/api/ledger/check` | 试算平衡校验 |
| POST | `/api/recon/run?channel=&force=` | 执行对账 |
| GET | `/api/recon/batches` | 对账批次列表 |
| GET | `/api/recon/diffs?batchNo=` | 批次差异明细 |
| POST | `/api/recon/diffs/{id}/handle` | 处理差异（`SUPPLEMENT` / `WRITE_OFF` / `IGNORE`） |
| POST | `/api/recon/compensate` | 手动触发超时补偿 |
| GET | `/api/messages` | 本地消息列表 |
| POST | `/api/messages/dispatch` | 手动投递一轮 |
| GET | `/api/stats` | 首页统计 |

## 数据模型

| 表 | 作用 |
|---|---|
| `pay_order` | 支付单主表，状态机字段 + 乐观锁版本号 |
| `pay_notify_log` | 渠道回调流水，`notify_id` 唯一索引保证幂等，保留原始报文用于审计 |
| `mock_channel_trade` | 模拟渠道交易（仅演示用，真实场景由渠道持有） |
| `account` | 账户（资产类 / 负债类），余额为快照 |
| `account_flow` | 记账流水（只增不改），`(biz_no, account_no, direction)` 唯一 |
| `local_message` | 本地消息表，状态 + 重试次数 + 下次重试时间 |
| `recon_batch` | 对账批次，`(bill_date, channel)` 唯一 |
| `recon_diff` | 差错明细，分类记录差异并保留处理痕迹 |

## 关键设计说明

### 金额

所有金额字段使用 `BIGINT` 存储**分**，展示层才转换为元，避免浮点误差。

### 状态迁移

状态机规则集中在一处（`PayStatus.TRANSITIONS`），业务代码只能通过 `canTransitionTo()` 判断。更新状态使用条件更新：

```sql
UPDATE pay_order SET status = 'CLOSED', version = version + 1
WHERE pay_no = ? AND status = 'INIT'
```

判断与执行在同一条 SQL 内完成，避免并发下状态被覆盖。

### 回调安全四道防线

1. HMAC-SHA256 验签（恒定时间比较，防时序攻击）
2. 时间戳 5 分钟窗口
3. Redis nonce（`SET NX EX`）拦截原样重放
4. `pay_notify_log.notify_id` 唯一索引拦截渠道重复通知

### 金额校验

回调金额只用于比对，**永远以本地支付单金额为准**，防止伪造回调篡改金额。

### 复式记账

每笔成功支付生成两条分录：

```
借：渠道应收账户（资产增加）
贷：商户待结算账户（负债增加）
```

通过 `sum(借方) == sum(贷方)` 做试算平衡，可随时发现账目异常。

### 本地消息表

「更新状态 + 记账 + 写消息」在同一事务内完成，把不可靠的 MQ 投递转换为可靠的本地写入，再由定时任务投递，失败按指数退避重试（5s → 10s → 20s … 上限 300s，最多 10 次）。

消费端使用 Redis `SETNX` 按消息号去重，保证 at-least-once 投递下的业务幂等。

### 补偿机制

回调只是加速通知，最终真相以主动查单为准：

- 只扫描「PAYING 超过 30 秒」的单，避免与正常回调竞争；
- 渠道返回成功 → 走统一成功入口（与回调共用同一份状态迁移与记账逻辑）；
- 渠道未支付且已过支付有效期 → 才允许关单，避免「钱收了单关了」。

## 本地验证场景

`api.http` 中提供完整可执行用例，按顺序执行即可复现：

| 场景 | 验证点 |
|---|---|
| 正常支付 | 回调 → 状态 SUCCESS → 记账 → 消息投递 |
| 重复回调（DUP） | nonce 拦截，不重复处理 |
| 金额篡改（AMOUNT_TAMPER） | 验签通过但金额校验拒绝，状态保持 PAYING |
| 回调丢失（LOST） | 补偿任务主动查单后自动修正为 SUCCESS |
| 对账差异 | 注入渠道单边账单，对账产出 `CHANNEL_ONLY` |
| 差错处理 | 补单后重新对账差异消失，记账同步生成 |

## 已知限制

诚实列出，便于后续演进：

- **渠道为自研模拟**：真实接入需要适配支付宝/微信的签名算法、证书管理与退款接口；
- **单商户**：未实现多商户隔离与分账；
- **账单日口径**：按支付单创建时间划分，真实渠道按结算日划分，跨零点交易会产生差异；
- **消息可靠性**：未开启 RabbitMQ publisher confirm，极端情况下存在「本地标记已发送但 broker 未收到」的窗口；
- **对账规模**：全量加载进内存比对，数据量大时需改为分页游标 + 分批比对；
- **管理后台**：无登录鉴权、无分页、无操作审计；
- **退款**：未实现退款流程与退款对账。

## 项目结构

```
src/main/java/com/zyh/pay
├── common/        统一返回、业务异常、全局异常处理
├── config/        Redis、RabbitMQ、RestTemplate、Web 配置
├── controller/    支付单、回调、渠道模拟、账务、对账、消息、统计
├── dto/           请求对象
├── entity/        表实体
├── enums/         支付状态枚举与状态机
├── listener/      MQ 消费者
├── mapper/        MyBatis-Plus Mapper
├── service/       业务逻辑
├── task/          补偿、消息投递、对账定时任务
└── vo/            视图对象
```
