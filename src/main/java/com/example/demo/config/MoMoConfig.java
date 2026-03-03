package com.example.demo.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;

@Component
public class MoMoConfig {

    @Value("${momo.partner-code}")
    public String partnerCode;

    @Value("${momo.access-key}")
    public String accessKey;

    @Value("${momo.secret-key}")
    public String secretKey;

    @Value("${momo.api-endpoint}")
    public String apiEndpoint;

    @Value("${momo.return-url}")
    public String returnUrl;

    @Value("${momo.notify-url}")
    public String notifyUrl;

    public static String hmacSHA256(String data, String key) throws NoSuchAlgorithmException, InvalidKeyException {
        Mac hmac256 = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKeySpec = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        hmac256.init(secretKeySpec);
        byte[] result = hmac256.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return java.util.HexFormat.of().formatHex(result).toLowerCase();
    }
}
