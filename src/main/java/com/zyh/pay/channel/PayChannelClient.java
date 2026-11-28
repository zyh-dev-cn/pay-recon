package com.zyh.pay.channel;

/**
 * 渠道适配接口。
 * 接入真实支付宝/微信时，只需要新增一个实现类，平台侧代码不用改。
 */
public interface PayChannelClient {

    String channelCode();

    ChannelTrade createTrade(String payNo, Long amount);

    ChannelTrade queryTrade(String channelTradeNo);
}
