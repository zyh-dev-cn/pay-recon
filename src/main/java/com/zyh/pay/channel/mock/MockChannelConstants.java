package com.zyh.pay.channel.mock;

public final class MockChannelConstants {

    /**
     * 演示用密钥。生产环境应放在配置中心/密钥管理服务中，不能硬编码。
     */
    public static final String SECRET = "mock-channel-secret-2026";

    public static final String CHANNEL_CODE = "MOCK_ALIPAY";

    private MockChannelConstants() {
    }
}
