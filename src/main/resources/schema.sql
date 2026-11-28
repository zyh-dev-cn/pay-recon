-- ============================================================
-- 聚合支付与自动对账平台 - 建表脚本
-- 约定：所有金额字段单位为「分」，类型 BIGINT
-- ============================================================

-- 1. 支付单
CREATE TABLE IF NOT EXISTS pay_order (
    id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    pay_no           VARCHAR(32)  NOT NULL COMMENT '平台支付单号',
    biz_order_no     VARCHAR(64)  NOT NULL COMMENT '业务订单号（如秒杀订单号）',
    app_id           VARCHAR(32)  NOT NULL COMMENT '商户应用ID',
    amount           BIGINT       NOT NULL COMMENT '支付金额（分）',
    channel          VARCHAR(16)  NOT NULL COMMENT '支付渠道：MOCK_ALIPAY/MOCK_WECHAT',
    status           VARCHAR(16)  NOT NULL COMMENT '状态：INIT/PAYING/SUCCESS/FAILED/CLOSED',
    channel_trade_no VARCHAR(64)  DEFAULT NULL COMMENT '渠道交易号',
    expire_time      DATETIME     NOT NULL COMMENT '支付超时时间',
    version          INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    create_time      DATETIME     NOT NULL COMMENT '创建时间',
    update_time      DATETIME     NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_pay_no (pay_no),
    UNIQUE KEY uk_app_biz (app_id, biz_order_no),
    KEY idx_status_expire (status, expire_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '支付单';

-- 2. 渠道回调流水（幂等表）
CREATE TABLE IF NOT EXISTS pay_notify_log (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    notify_id      VARCHAR(64)  NOT NULL COMMENT '渠道回调唯一ID',
    pay_no         VARCHAR(32)  NOT NULL COMMENT '平台支付单号',
    channel        VARCHAR(16)  NOT NULL COMMENT '支付渠道',
    raw_body       TEXT         NOT NULL COMMENT '原始回调报文',
    sign           VARCHAR(128) NOT NULL COMMENT '渠道签名',
    process_status TINYINT      NOT NULL DEFAULT 0 COMMENT '0待处理 1成功 2重复 3失败',
    create_time    DATETIME     NOT NULL COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_notify_id (notify_id),
    KEY idx_pay_no (pay_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '渠道回调流水';

-- 3. 账户
CREATE TABLE IF NOT EXISTS account (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    account_no   VARCHAR(32) NOT NULL COMMENT '账户号',
    account_name VARCHAR(64) NOT NULL COMMENT '账户名称',
    account_type VARCHAR(24) NOT NULL COMMENT 'USER_SETTLE商户待结算/CHANNEL_RECEIVABLE渠道应收',
    balance      BIGINT      NOT NULL DEFAULT 0 COMMENT '余额（分）',
    version      INT         NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    create_time  DATETIME    NOT NULL COMMENT '创建时间',
    update_time  DATETIME    NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_account_no (account_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '账户';

-- 4. 账务流水（复式记账分录）
CREATE TABLE IF NOT EXISTS account_flow (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    flow_no       VARCHAR(40) NOT NULL COMMENT '分录号',
    biz_no        VARCHAR(32) NOT NULL COMMENT '业务单号（支付单号）',
    account_no    VARCHAR(32) NOT NULL COMMENT '账户号',
    direction     CHAR(1)     NOT NULL COMMENT 'D借 / C贷',
    amount        BIGINT      NOT NULL COMMENT '金额（分）',
    balance_after BIGINT      NOT NULL COMMENT '记账后余额（分）',
    create_time   DATETIME    NOT NULL COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_flow_no (flow_no),
    UNIQUE KEY uk_biz_account_dir (biz_no, account_no, direction),
    KEY idx_biz_no (biz_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '账务流水';

-- 5. 本地消息表
CREATE TABLE IF NOT EXISTS local_message (
    id             BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    msg_no         VARCHAR(40) NOT NULL COMMENT '消息号',
    biz_no         VARCHAR(32) NOT NULL COMMENT '业务单号（支付单号）',
    exchange_name  VARCHAR(64) NOT NULL COMMENT '交换机',
    routing_key    VARCHAR(64) NOT NULL COMMENT '路由键',
    payload        TEXT        NOT NULL COMMENT '消息体JSON',
    status         TINYINT     NOT NULL DEFAULT 0 COMMENT '0待发送 1已发送 2失败',
    retry_count    INT         NOT NULL DEFAULT 0 COMMENT '重试次数',
    next_retry_time DATETIME   NOT NULL COMMENT '下次重试时间',
    create_time    DATETIME    NOT NULL COMMENT '创建时间',
    update_time    DATETIME    NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_msg_no (msg_no),
    KEY idx_status_retry (status, next_retry_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '本地消息表';

-- 6. 对账批次
CREATE TABLE IF NOT EXISTS recon_batch (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    batch_no      VARCHAR(40) NOT NULL COMMENT '批次号',
    bill_date     DATE        NOT NULL COMMENT '账单日期',
    channel       VARCHAR(16) NOT NULL COMMENT '支付渠道',
    total_count   INT         NOT NULL DEFAULT 0 COMMENT '渠道账单总笔数',
    total_amount  BIGINT      NOT NULL DEFAULT 0 COMMENT '渠道账单总金额（分）',
    matched_count INT         NOT NULL DEFAULT 0 COMMENT '匹配成功笔数',
    diff_count    INT         NOT NULL DEFAULT 0 COMMENT '差异笔数',
    status        VARCHAR(16) NOT NULL COMMENT 'RUNNING/FINISHED/FAILED',
    create_time   DATETIME    NOT NULL COMMENT '创建时间',
    update_time   DATETIME    NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_batch (bill_date, channel)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '对账批次';

-- 7. 差错明细
CREATE TABLE IF NOT EXISTS recon_diff (
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    batch_no          VARCHAR(40)  NOT NULL COMMENT '批次号',
    diff_type         VARCHAR(24)  NOT NULL COMMENT 'LOCAL_ONLY/CHANNEL_ONLY/AMOUNT_MISMATCH/STATUS_MISMATCH',
    pay_no            VARCHAR(32)  DEFAULT NULL COMMENT '平台支付单号',
    channel_trade_no  VARCHAR(64)  DEFAULT NULL COMMENT '渠道交易号',
    local_amount      BIGINT       DEFAULT NULL COMMENT '本地金额（分）',
    channel_amount    BIGINT       DEFAULT NULL COMMENT '渠道金额（分）',
    status            TINYINT      NOT NULL DEFAULT 0 COMMENT '0待处理 1已处理 2已忽略',
    handle_type       VARCHAR(24)  DEFAULT NULL COMMENT 'FIX_BY_CHANNEL/WRITE_OFF',
    handle_remark     VARCHAR(255) DEFAULT NULL COMMENT '处理备注',
    handle_time       DATETIME     DEFAULT NULL COMMENT '处理时间',
    create_time       DATETIME     NOT NULL COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_batch_no (batch_no),
    KEY idx_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '对账差错明细';

-- 初始账户
INSERT IGNORE INTO account (account_no, account_name, account_type, balance, version, create_time, update_time)
VALUES ('ACC_USER_SETTLE', '商户待结算账户', 'USER_SETTLE', 0, 0, NOW(), NOW()),
       ('ACC_CHANNEL_RECEIVABLE', '渠道应收账户', 'CHANNEL_RECEIVABLE', 0, 0, NOW(), NOW());

-- 8. 模拟渠道交易表（仅演示用，真实场景数据在渠道服务器上）
CREATE TABLE IF NOT EXISTS mock_channel_trade (
    id               BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    channel_trade_no VARCHAR(64) NOT NULL COMMENT '渠道交易号',
    pay_no           VARCHAR(32) NOT NULL COMMENT '平台支付单号',
    amount           BIGINT      NOT NULL COMMENT '金额（分）',
    status           VARCHAR(16) NOT NULL COMMENT 'WAITING/SUCCESS',
    create_time      DATETIME    NOT NULL COMMENT '创建时间',
    pay_time         DATETIME    DEFAULT NULL COMMENT '支付完成时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_channel_trade_no (channel_trade_no),
    KEY idx_pay_no (pay_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '模拟渠道交易';
