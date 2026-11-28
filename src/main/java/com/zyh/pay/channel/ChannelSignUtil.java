package com.zyh.pay.channel;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 渠道签名工具：HMAC-SHA256。
 * 双方用同一个密钥对「同样的内容」计算摘要，签名一致说明报文没被篡改。
 */
public final class ChannelSignUtil {

    private static final String ALGORITHM = "HmacSHA256";

    private ChannelSignUtil() {
    }

    public static String buildContent(String payNo, String channelTradeNo, Long amount,
                                      String status, Long timestamp, String nonce) {
        return payNo + "|" + channelTradeNo + "|" + amount + "|" + status + "|" + timestamp + "|" + nonce;
    }

    public static String sign(String secret, String content) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            byte[] digest = mac.doFinal(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("签名计算失败", e);
        }
    }

    public static boolean verify(String secret, String content, String sign) {
        if (sign == null) {
            return false;
        }
        String expected = sign(secret, content);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                sign.getBytes(StandardCharsets.UTF_8));
    }
}
