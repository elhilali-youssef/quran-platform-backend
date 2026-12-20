package com.example.quranplatform.common.storage.impl;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.storage.DownloadClaims;
import com.example.quranplatform.common.storage.SignedTokenService;
import com.example.quranplatform.common.storage.UploadClaims;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

@Service
public class SignedTokenServiceImpl implements SignedTokenService {
    private final byte[] secret;

    public SignedTokenServiceImpl(AppProperties properties) {
        this.secret = properties.getSecurity().getTokenSecret().getBytes(StandardCharsets.UTF_8);
    }

    public String createUploadToken(String key, long maxBytes, long ttlSeconds) {
        long exp = Instant.now().plusSeconds(ttlSeconds).getEpochSecond();
        return sign("U|" + b64(key) + "|" + exp + "|" + maxBytes);
    }

    public String createDownloadToken(String key, String filename, long ttlSeconds) {
        long exp = Instant.now().plusSeconds(ttlSeconds).getEpochSecond();
        return sign("D|" + b64(key) + "|" + exp + "|" + b64(filename == null ? "download" : filename));
    }

    public UploadClaims validateUploadToken(String token) {
        String payload = verify(token);
        String[] p = payload.split("\\|", -1);
        if (p.length != 4 || !"U".equals(p[0])) throw invalid();
        UploadClaims claims = new UploadClaims(unb64(p[1]), Long.parseLong(p[3]), Instant.ofEpochSecond(Long.parseLong(p[2])));
        if (claims.expiresAt().isBefore(Instant.now())) throw invalid();
        return claims;
    }

    public DownloadClaims validateDownloadToken(String token) {
        String payload = verify(token);
        String[] p = payload.split("\\|", -1);
        if (p.length != 4 || !"D".equals(p[0])) throw invalid();
        DownloadClaims claims = new DownloadClaims(unb64(p[1]), unb64(p[3]), Instant.ofEpochSecond(Long.parseLong(p[2])));
        if (claims.expiresAt().isBefore(Instant.now())) throw invalid();
        return claims;
    }

    private ApiException invalid() {
        return new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "The storage token is invalid or expired.");
    }

    private String sign(String payload) {
        try {
            String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            String sig = Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(encoded.getBytes(StandardCharsets.UTF_8)));
            return encoded + "." + sig;
        } catch (Exception e) {
            throw new IllegalStateException("Unable to sign token", e);
        }
    }

    private String verify(String token) {
        if (token == null) throw invalid();
        int dot = token.lastIndexOf('.');
        if (dot <= 0 || dot == token.length() - 1) throw invalid();
        String encoded = token.substring(0, dot);
        String providedSig = token.substring(dot + 1);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            String expected = Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(encoded.getBytes(StandardCharsets.UTF_8)));
            if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), providedSig.getBytes(StandardCharsets.UTF_8))) throw invalid();
            return new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw invalid();
        }
    }

    private String b64(String v) { return Base64.getUrlEncoder().withoutPadding().encodeToString(v.getBytes(StandardCharsets.UTF_8)); }
    private String unb64(String v) { return new String(Base64.getUrlDecoder().decode(v), StandardCharsets.UTF_8); }
}
