package com.tenantly.crm.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.security.JwtProperties;
import com.tenantly.crm.web.error.InvalidCustomFieldException;
import io.jsonwebtoken.io.Decoders;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class KeysetCursorCodec {
    private static final String HMAC = "HmacSHA256";
    private final ObjectMapper objectMapper;
    private final SecretKeySpec secretKey;

    public KeysetCursorCodec(ObjectMapper objectMapper, JwtProperties properties) {
        this.objectMapper = objectMapper;
        this.secretKey = new SecretKeySpec(Decoders.BASE64.decode(properties.secret()), HMAC);
    }

    public String encode(Cursor cursor) {
        try {
            byte[] payload = objectMapper.writeValueAsBytes(cursor);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(payload) + "." +
                Base64.getUrlEncoder().withoutPadding().encodeToString(sign(payload));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not encode pagination cursor", ex);
        }
    }

    public Cursor decode(String token, String expectedFingerprint) {
        try {
            if (token == null || token.length() > 2048) throw invalidCursor();
            String[] parts = token.split("\\.", -1);
            if (parts.length != 2) throw invalidCursor();
            byte[] payload = Base64.getUrlDecoder().decode(parts[0]);
            byte[] signature = Base64.getUrlDecoder().decode(parts[1]);
            if (!MessageDigest.isEqual(signature, sign(payload))) throw invalidCursor();
            Cursor cursor = objectMapper.readValue(payload, Cursor.class);
            if (!expectedFingerprint.equals(cursor.fingerprint())) throw invalidCursor();
            return cursor;
        } catch (InvalidCustomFieldException ex) {
            throw ex;
        } catch (Exception ex) {
            throw invalidCursor();
        }
    }

    private byte[] sign(byte[] payload) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(secretKey);
            return mac.doFinal(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not sign pagination cursor", ex);
        }
    }

    private InvalidCustomFieldException invalidCursor() {
        return new InvalidCustomFieldException("Invalid pagination cursor");
    }

    public record Cursor(String fingerprint, String createdAt, String recordId, String sortValue) { }
}
